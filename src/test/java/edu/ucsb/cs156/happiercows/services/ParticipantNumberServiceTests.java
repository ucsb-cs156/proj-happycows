package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.ParticipantNumber;
import edu.ucsb.cs156.happiercows.errors.ResearchDataRefusedException;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ParticipantNumberRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/** The participant identifiers of the research data (see issue #515) */
@ExtendWith(SpringExtension.class)
@Import(ParticipantNumberService.class)
@ContextConfiguration
public class ParticipantNumberServiceTests {
    private static final long GAME = 12L;
    private static final Instant NOW = Instant.parse("2026-12-18T18:00:00Z");
    private static final Instant EARLIER = Instant.parse("2026-12-01T18:00:00Z");

    @MockBean ParticipantNumberRepository participantNumberRepository;
    @MockBean GameRepository gameRepository;

    @Autowired ParticipantNumberService service;

    private final Game game = Game.builder().id(GAME).name("Chem Cows").build();
    private final List<ParticipantNumber> given = new ArrayList<>();

    /** Returns the given indexes in order, and checks the bound that each draw has */
    private static class Draws extends Random {
        private final int[] indexes;
        private final List<Integer> bounds = new ArrayList<>();

        Draws(int... indexes) {
            this.indexes = indexes;
        }

        @Override
        public int nextInt(int bound) {
            int index = indexes[bounds.size()];
            bounds.add(bound);
            return index;
        }
    }

    @BeforeEach
    void setUp() {
        when(gameRepository.findForUpdate(GAME)).thenReturn(Optional.of(game));
        when(participantNumberRepository.findAllByGameId(GAME)).thenReturn(given);
        when(participantNumberRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void alreadyGiven(long userId, int number) {
        given.add(ParticipantNumber.builder().id(given.size() + 1).gameId(GAME).userId(userId)
                .participantNumber(number).assignedAt(EARLIER).build());
    }

    private List<ParticipantNumber> saved(int count) {
        ArgumentCaptor<ParticipantNumber> captor = ArgumentCaptor.forClass(ParticipantNumber.class);
        verify(participantNumberRepository, times(count)).save(captor.capture());
        return captor.getAllValues();
    }

    @Test
    public void an_identifier_is_the_game_followed_by_the_three_digits() {
        assertEquals(12345L, ParticipantNumberService.identifier(12, 345));
        assertEquals(1100L, ParticipantNumberService.identifier(1, 100));
        assertEquals(1999L, ParticipantNumberService.identifier(1, 999));
        assertEquals(1_000_000_123L, ParticipantNumberService.identifier(1_000_000, 123));
        assertEquals(900, ParticipantNumberService.NUMBERS_PER_GAME);
    }

    @Test
    public void new_players_get_random_numbers_that_are_saved() {
        // From 100..999, index 0 is 100; then index 898 of 101..999 is 999;
        // then index 445 of 101..998 is 546.
        Draws draws = new Draws(0, 898, 445);
        service.random = draws;

        Map<Long, Long> identifiers = service.identifiers(game, List.of(30L, 10L, 20L), NOW);

        // in the order of the user ids, not of the list
        assertEquals(Map.of(10L, 12100L, 20L, 12999L, 30L, 12546L), identifiers);
        assertEquals(List.of(900, 899, 898), draws.bounds);
        assertEquals(List.of(
                        ParticipantNumber.builder().gameId(GAME).userId(10).participantNumber(100).assignedAt(NOW).build(),
                        ParticipantNumber.builder().gameId(GAME).userId(20).participantNumber(999).assignedAt(NOW).build(),
                        ParticipantNumber.builder().gameId(GAME).userId(30).participantNumber(546).assignedAt(NOW).build()),
                saved(3));
    }

    @Test
    public void the_game_is_locked_before_the_numbers_are_read() {
        service.random = new Draws(0);

        service.identifiers(game, List.of(10L), NOW);

        InOrder order = inOrder(gameRepository, participantNumberRepository);
        order.verify(gameRepository).findForUpdate(GAME);
        order.verify(participantNumberRepository).findAllByGameId(GAME);
    }

    @Test
    public void players_keep_their_numbers_and_nobody_gets_a_number_that_was_given() {
        alreadyGiven(10, 100);
        alreadyGiven(20, 250);
        // somebody who changed to no, and is not asked about now
        alreadyGiven(99, 101);
        // Index 0 of 102..249 and 251..999 is 102; then index 147 of 103..249
        // and 251..999 is 251.
        Draws draws = new Draws(0, 147);
        service.random = draws;

        Map<Long, Long> identifiers = service.identifiers(game, List.of(10L, 20L, 30L, 40L), NOW);

        assertEquals(Map.of(10L, 12100L, 20L, 12250L, 30L, 12102L, 40L, 12251L), identifiers);
        assertEquals(List.of(897, 896), draws.bounds);
        assertEquals(List.of(30L, 40L), saved(2).stream().map(ParticipantNumber::getUserId).toList());
    }

    @Test
    public void players_who_all_have_numbers_need_no_draw() {
        alreadyGiven(10, 555);
        Draws draws = new Draws();
        service.random = draws;

        assertEquals(Map.of(10L, 12555L), service.identifiers(game, List.of(10L), NOW));

        assertEquals(List.of(), draws.bounds);
        verify(participantNumberRepository, never()).save(any());
    }

    @Test
    public void the_last_free_numbers_can_be_given() {
        IntStream.rangeClosed(100, 997).forEach(number -> alreadyGiven(1000 + number, number));
        service.random = new Draws(1, 0);

        Map<Long, Long> identifiers = service.identifiers(game, List.of(1L, 2L), NOW);

        assertEquals(Map.of(1L, 12999L, 2L, 12998L), identifiers);
    }

    @Test
    public void refuses_when_the_game_has_too_few_numbers_left() {
        IntStream.rangeClosed(100, 997).forEach(number -> alreadyGiven(1000 + number, number));
        service.random = new Draws(0, 0, 0);

        ResearchDataRefusedException refused = assertThrows(ResearchDataRefusedException.class,
                () -> service.identifiers(game, List.of(1L, 2L, 3L, 1100L), NOW));

        assertEquals("Game \"Chem Cows\" has no participant numbers left for 3 more players. Participant numbers have"
                + " three digits, so a game can have at most 900 participants, and 898 of them are taken.",
                refused.getMessage());
        verify(participantNumberRepository, never()).save(any());
    }

    @Test
    public void numbers_are_drawn_with_a_secure_random_number_generator() {
        assertInstanceOf(SecureRandom.class, new ParticipantNumberService().random);
    }

    @Test
    public void secure_draws_give_different_numbers_from_100_to_999() {
        service.random = new ParticipantNumberService().random;
        List<Long> userIds = IntStream.rangeClosed(1, 900).mapToObj(Long::valueOf).toList();

        Map<Long, Long> identifiers = service.identifiers(game, userIds, NOW);

        assertEquals(
                IntStream.rangeClosed(12100, 12999).mapToObj(Long::valueOf).toList(),
                identifiers.values().stream().sorted().toList());
    }
}
