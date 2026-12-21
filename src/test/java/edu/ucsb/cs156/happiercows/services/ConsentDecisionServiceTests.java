package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingChangedException;
import edu.ucsb.cs156.happiercows.errors.ConsentDecisionRefusedException;
import edu.ucsb.cs156.happiercows.errors.CourseAccessDeniedException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.GameHiddenException;
import edu.ucsb.cs156.happiercows.models.ConsentDecisionParams;
import edu.ucsb.cs156.happiercows.models.MyConsentDecision;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentDecisionRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;

@ExtendWith(SpringExtension.class)
@Import(ConsentDecisionService.class)
@ContextConfiguration
public class ConsentDecisionServiceTests {
    private static final long PLAYER = 4L;
    private static final long GAME = 2L;
    private static final long BRIEFING = 7L;
    private static final long NEW_BRIEFING = 8L;

    @MockBean
    ConsentDecisionRepository consentDecisionRepository;

    @MockBean
    ConsentBriefingRepository consentBriefingRepository;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    CourseAccessService courseAccessService;

    @Autowired
    ConsentDecisionService service;

    private final User player = User.builder().id(PLAYER).email("pat@example.org").build();
    private final ConsentBriefing briefing = new ConsentBriefing();
    private Game game;

    @BeforeEach
    void setUp() {
        briefing.setId(BRIEFING);
        game = Game.builder().id(GAME).name("Chem Cows").consentBriefingId(BRIEFING).build();
        when(gameRepository.findForUpdate(GAME)).thenReturn(Optional.of(game));
        when(gameRepository.findById(GAME)).thenReturn(Optional.of(game));
        when(courseAccessService.isEligibleForGame(player, game)).thenReturn(true);
        when(consentBriefingRepository.findById(BRIEFING)).thenReturn(Optional.of(briefing));
        when(consentDecisionRepository.save(any())).thenAnswer(invocation -> {
            ConsentDecision decision = invocation.getArgument(0);
            decision.setId(11L);
            return decision;
        });
    }

    private ConsentDecisionParams params(boolean agreed) {
        return ConsentDecisionParams.builder()
                .gameId(GAME).consentBriefingId(BRIEFING).agreed(agreed).fullName("Pat Player").build();
    }

    private void decidedBefore(long briefingId) {
        when(consentDecisionRepository.existsByUserIdAndGameIdAndConsentBriefingId(PLAYER, GAME, briefingId))
                .thenReturn(true);
    }

    private ConsentDecision saved() {
        ArgumentCaptor<ConsentDecision> captor = ArgumentCaptor.forClass(ConsentDecision.class);
        verify(consentDecisionRepository).save(captor.capture());
        return captor.getValue();
    }

    private void assertRefused(String message, ConsentDecisionParams params) {
        ConsentDecisionRefusedException e = assertThrows(ConsentDecisionRefusedException.class,
                () -> service.record(player, params));
        assertEquals(message, e.getMessage());
        verify(consentDecisionRepository, never()).save(any());
    }

    // which briefings a player may read

    @Test
    void a_player_can_read_the_briefing_that_a_game_asks_about() {
        assertSame(briefing, service.findBriefing(player, GAME, BRIEFING));
    }

    @Test
    void a_player_cannot_read_a_briefing_that_they_were_not_asked_about() {
        assertThrows(ConsentBriefingChangedException.class, () -> service.findBriefing(player, GAME, NEW_BRIEFING));
        when(courseAccessService.isEligibleForGame(player, game)).thenReturn(false);
        assertThrows(CourseAccessDeniedException.class, () -> service.findBriefing(player, GAME, BRIEFING));
        verify(consentBriefingRepository, never()).findById(any());
    }

    @Test
    void a_player_can_always_read_a_briefing_that_they_decided_about() {
        decidedBefore(BRIEFING);
        when(gameRepository.findForUpdate(GAME)).thenReturn(Optional.empty());

        assertSame(briefing, service.findBriefing(player, GAME, BRIEFING));
    }

    @Test
    void a_briefing_that_is_missing_is_not_found() {
        when(consentBriefingRepository.findById(BRIEFING)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findBriefing(player, GAME, BRIEFING));
    }

    // what a decision needs

    @Test
    void a_player_can_say_yes_to_the_briefing_of_a_game_they_may_join() {
        Instant before = Instant.now();

        MyConsentDecision result = service.record(player, params(true));

        ConsentDecision decision = saved();
        assertEquals(PLAYER, decision.getUserId());
        assertEquals(GAME, decision.getGameId());
        assertEquals(BRIEFING, decision.getConsentBriefingId());
        assertTrue(decision.isAgreed());
        assertEquals("Pat Player", decision.getFullName());
        assertFalse(decision.getDecidedAt().isBefore(before));
        assertFalse(decision.getDecidedAt().isAfter(Instant.now()));
        assertEquals(new MyConsentDecision(11L, GAME, "Chem Cows", briefing, true, "Pat Player",
                decision.getDecidedAt()), result);
        // the game was locked, so that its briefing could not change in between
        verify(gameRepository).findForUpdate(GAME);
    }

    @Test
    void a_player_can_say_no_to_the_briefing_of_a_game_they_may_join() {
        service.record(player, params(false));

        assertFalse(saved().isAgreed());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void a_decision_must_be_signed(String fullName) {
        ConsentDecisionParams params = params(true);
        params.setFullName(fullName);

        assertRefused("Type your full name to sign your decision.", params);
    }

    @Test
    void a_signature_is_saved_without_spaces_around_it_and_may_be_as_long_as_the_column() {
        ConsentDecisionParams params = params(true);
        String longName = "P".repeat(255);
        params.setFullName("  " + longName + "\n");

        service.record(player, params);

        assertEquals(longName, saved().getFullName());
    }

    @Test
    void a_signature_cannot_be_longer_than_the_column() {
        ConsentDecisionParams params = params(true);
        params.setFullName("P".repeat(256));

        assertRefused("Your full name can have at most 255 characters.", params);
    }

    @Test
    void a_decision_must_say_yes_or_no_and_name_the_game_and_the_briefing() {
        assertRefused("Choose yes or no.", ConsentDecisionParams.builder()
                .gameId(GAME).consentBriefingId(BRIEFING).fullName("Pat Player").build());
        assertRefused("Choose yes or no.", ConsentDecisionParams.builder()
                .consentBriefingId(BRIEFING).agreed(true).fullName("Pat Player").build());
        assertRefused("Choose yes or no.", ConsentDecisionParams.builder()
                .gameId(GAME).agreed(true).fullName("Pat Player").build());
    }

    // only for a game that the player may join, and its briefing now

    @Test
    void nobody_can_decide_about_a_game_that_does_not_exist() {
        when(gameRepository.findForUpdate(GAME)).thenReturn(Optional.empty());

        EntityNotFoundException e = assertThrows(EntityNotFoundException.class,
                () -> service.record(player, params(true)));
        assertEquals("Game with id 2 not found", e.getMessage());
    }

    @Test
    void nobody_can_decide_about_a_hidden_game_for_the_first_time() {
        game.setHidden(true);

        assertThrows(GameHiddenException.class, () -> service.record(player, params(false)));
        verify(consentDecisionRepository, never()).save(any());
    }

    @Test
    void a_player_cannot_decide_about_a_game_that_they_may_not_join() {
        when(courseAccessService.isEligibleForGame(player, game)).thenReturn(false);

        assertThrows(CourseAccessDeniedException.class, () -> service.record(player, params(true)));
        verify(consentDecisionRepository, never()).save(any());
    }

    @Test
    void a_yes_to_a_briefing_that_was_replaced_is_refused() {
        game.setConsentBriefingId(NEW_BRIEFING);
        // even if the player decided about it before
        decidedBefore(BRIEFING);

        ConsentBriefingChangedException e = assertThrows(ConsentBriefingChangedException.class,
                () -> service.record(player, params(true)));
        assertEquals("The consent briefing for game \"Chem Cows\" was replaced while you were reading it."
                + " Please read the new one, and decide again.", e.getMessage());
        verify(consentDecisionRepository, never()).save(any());
    }

    @Test
    void a_first_decision_about_a_briefing_that_was_removed_is_refused() {
        game.setConsentBriefingId(null);

        ConsentBriefingChangedException e = assertThrows(ConsentBriefingChangedException.class,
                () -> service.record(player, params(false)));
        assertEquals("The consent briefing for game \"Chem Cows\" was removed while you were reading it."
                + " The game does not ask for a decision any more.", e.getMessage());
        verify(consentDecisionRepository, never()).save(any());
    }

    // a player can always change a decision to no

    @Test
    void a_player_can_say_no_to_a_briefing_they_decided_about_whatever_has_happened_to_the_game() {
        decidedBefore(BRIEFING);
        // replaced, hidden, not open to the player any more, and then deleted
        game.setConsentBriefingId(NEW_BRIEFING);
        game.setHidden(true);
        when(courseAccessService.isEligibleForGame(player, game)).thenReturn(false);
        when(gameRepository.findById(GAME)).thenReturn(Optional.empty());

        MyConsentDecision result = service.record(player, params(false));

        assertFalse(saved().isAgreed());
        assertNull(result.gameName());
        assertSame(briefing, result.consentBriefing());
        verify(gameRepository, never()).findForUpdate(anyLong());
    }

    @Test
    void saying_no_again_still_names_the_game_if_it_is_there() {
        decidedBefore(BRIEFING);

        assertEquals("Chem Cows", service.record(player, params(false)).gameName());
        verify(gameRepository, never()).findForUpdate(anyLong());
    }

    // joining

    @Test
    void a_player_has_decided_about_a_game_with_no_briefing() {
        game.setConsentBriefingId(null);

        assertTrue(service.hasDecided(player, game));
        verify(consentDecisionRepository, never()).existsByUserIdAndGameIdAndConsentBriefingId(
                anyLong(), anyLong(), anyLong());
    }

    @Test
    void a_player_has_decided_only_about_the_briefing_that_they_answered() {
        decidedBefore(BRIEFING);
        assertTrue(service.hasDecided(player, game));

        game.setConsentBriefingId(NEW_BRIEFING);
        assertFalse(service.hasDecided(player, game));
    }

    // a player's own decisions

    @Test
    void a_player_gets_their_decisions_with_their_briefings_and_games() {
        ConsentBriefing newBriefing = new ConsentBriefing();
        newBriefing.setId(NEW_BRIEFING);
        Instant then = Instant.parse("2026-12-01T10:00:00Z");
        ConsentDecision newest = new ConsentDecision(13L, PLAYER, 99L, NEW_BRIEFING, false, "Pat P.", then);
        ConsentDecision oldest = new ConsentDecision(12L, PLAYER, GAME, BRIEFING, true, "Pat Player", then);
        when(consentDecisionRepository.findAllByUserIdOrderByIdDesc(PLAYER)).thenReturn(List.of(newest, oldest));
        when(gameRepository.findAllById(List.of(99L, GAME))).thenReturn(List.of(game));
        when(consentBriefingRepository.findAllById(List.of(NEW_BRIEFING, BRIEFING)))
                .thenReturn(List.of(briefing, newBriefing));

        assertEquals(List.of(
                new MyConsentDecision(13L, 99L, null, newBriefing, false, "Pat P.", then),
                new MyConsentDecision(12L, GAME, "Chem Cows", briefing, true, "Pat Player", then)),
                service.findMine(player));
    }

    @Test
    void a_player_who_never_decided_gets_no_decisions() {
        when(consentDecisionRepository.findAllByUserIdOrderByIdDesc(PLAYER)).thenReturn(List.of());

        assertNotNull(service.findMine(player));
        assertTrue(service.findMine(player).isEmpty());
    }
}
