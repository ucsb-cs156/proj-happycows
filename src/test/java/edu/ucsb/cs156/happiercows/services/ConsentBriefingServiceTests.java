package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.ConsentElement;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingRefusedException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import edu.ucsb.cs156.happiercows.models.GameConsentBriefings;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentDecisionRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.server.ResponseStatusException;

/** Uses a real database, because the rules depend on what is attached to a game, and in which order. */
@DataJpaTest
@Import(ConsentBriefingService.class)
class ConsentBriefingServiceTests {

    @Autowired
    ConsentBriefingService service;

    @Autowired
    ConsentBriefingRepository briefingRepository;

    @Autowired
    ConsentDecisionRepository decisionRepository;

    @Autowired
    GameRepository gameRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    FarmerRepository farmerRepository;

    @Autowired
    EntityManager entityManager;

    private long owner;
    private Game game;
    private Game otherGame;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(User.builder().email("owner@example.org").build()).getId();
        game = saveGame("Chem Cows");
        otherGame = saveGame("Bio Cows");
    }

    private Game saveGame(String name) {
        return gameRepository.save(Game.builder().name(name).ownerId(owner)
                .startingDate(LocalDateTime.parse("2026-01-01T00:00:00"))
                .lastDate(LocalDateTime.parse("2026-02-01T00:00:00")).build());
    }

    private static List<ConsentElement> elements(ConsentBriefingContent content) {
        return List.of(content.getElement1(), content.getElement2(), content.getElement3(),
                content.getElement4(), content.getElement5(), content.getElement6(), content.getElement7(),
                content.getElement8(), content.getElement9());
    }

    private long saveBriefing() {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(owner);
        briefing.getContent().setTitle("Study");
        elements(briefing.getContent()).forEach(element -> element.setText("text"));
        return briefingRepository.save(briefing).getId();
    }

    private long attachNew(Game to) {
        long briefing = saveBriefing();
        service.chooseBriefing(to, briefing, owner, false);
        return briefing;
    }

    private void decide(long briefing) {
        decisionRepository.save(ConsentDecision.builder().userId(owner).gameId(game.getId())
                .consentBriefingId(briefing).agreed(false).fullName("Pat Player").decidedAt(Instant.now()).build());
    }

    // As it is in the database, and not as the service left it in memory
    private ConsentBriefing find(long briefing) {
        entityManager.flush();
        entityManager.clear();
        return briefingRepository.findById(briefing).get();
    }

    private void assertFree(long briefing) {
        ConsentBriefing saved = find(briefing);
        assertNull(saved.getGameId());
        assertNull(saved.getAttachedAt());
        assertFalse(saved.isLocked());
    }

    private void assertAttached(Game to, long briefing) {
        ConsentBriefing saved = find(briefing);
        assertEquals(to.getId(), saved.getGameId());
        assertNotNull(saved.getAttachedAt());
        assertTrue(saved.isLocked());
    }

    private String refusal(Runnable action) {
        return assertThrows(ConsentBriefingRefusedException.class, action::run).getMessage();
    }

    @Test
    void it_describes_the_briefings_of_a_game_without_saying_what_anybody_decided() {
        long first = attachNew(game);
        decide(first);
        ConsentBriefing second = briefingRepository.findById(saveBriefing()).get();
        second.getContent().setTitle("Approved study");
        second.setBetaTestMode(false);
        second.setProtocolReference("Protocol 7");
        service.chooseBriefing(game, second.getId(), owner, false);
        attachNew(otherGame);
        User pat = userRepository.save(User.builder().email("pat@example.org").fullName("Pat Player").build());
        farmerRepository.save(Farmer.builder().user(pat).game(game).build());

        Instant firstAttached = find(first).getAttachedAt();
        Instant secondAttached = find(second.getId()).getAttachedAt();
        List<GameConsentBriefings.Briefing> expected = List.of(
                new GameConsentBriefings.Briefing(second.getId(), "Approved study", secondAttached, true, false,
                        "Protocol 7", true, List.of()),
                new GameConsentBriefings.Briefing(first, "Study", firstAttached, false, true, null, false,
                        List.of("owner@example.org")));
        assertEquals(new GameConsentBriefings("Chem Cows", expected, List.of("Pat Player")), service.describe(game));

        service.stopAsking(game);

        GameConsentBriefings stopped = service.describe(game);
        assertEquals(List.of(false, false),
                stopped.briefings().stream().map(GameConsentBriefings.Briefing::active).toList());
        assertEquals(List.of(), stopped.notDecided());
    }

    @Test
    void choosing_a_briefing_attaches_it_and_makes_it_active() {
        long briefing = attachNew(game);

        assertEquals(briefing, game.getConsentBriefingId());
        assertAttached(game, briefing);
    }

    @Test
    void choosing_the_same_briefing_or_still_none_changes_nothing() {
        long briefing = attachNew(game);
        Instant attachedAt = find(briefing).getAttachedAt();

        service.chooseBriefing(game, briefing, owner, false);
        service.chooseBriefing(otherGame, null, owner, false);

        assertEquals(briefing, game.getConsentBriefingId());
        assertEquals(attachedAt, find(briefing).getAttachedAt());
        assertNull(otherGame.getConsentBriefingId());
    }

    @Test
    void a_replaced_briefing_stays_attached_and_is_not_active() {
        long first = attachNew(game);
        long second = attachNew(game);

        assertEquals(second, game.getConsentBriefingId());
        assertAttached(game, first);
        assertAttached(game, second);
    }

    @Test
    void a_briefing_can_be_in_only_one_game() {
        long active = attachNew(otherGame);
        long mine = attachNew(game);

        assertEquals("Consent briefing %d is already attached to game \"Bio Cows\".".formatted(active)
                        + " A briefing can be in only one game."
                        + " To use the same text in this game, duplicate the briefing and choose the copy.",
                refusal(() -> service.chooseBriefing(game, active, owner, true)));
        assertEquals(mine, game.getConsentBriefingId());

        // not even the earlier one of another game
        attachNew(otherGame);
        assertTrue(refusal(() -> service.chooseBriefing(game, active, owner, true)).contains("Bio Cows"));

        decide(active);
        service.releaseUndecided(otherGame.getId());
        gameRepository.deleteById(otherGame.getId());
        assertTrue(refusal(() -> service.chooseBriefing(game, active, owner, true))
                .startsWith("Consent briefing %d is already attached to a game that was deleted.".formatted(active)));
    }

    @Test
    void only_the_owner_or_an_admin_can_attach_a_briefing() {
        long briefing = saveBriefing();

        assertThrows(ResponseStatusException.class,
                () -> service.chooseBriefing(game, briefing, owner + 1, false));
        assertNull(game.getConsentBriefingId());
        assertFree(briefing);

        service.chooseBriefing(game, briefing, owner + 1, true);
        assertAttached(game, briefing);
    }

    // See issue #504
    @Test
    void a_briefing_must_have_the_owner_of_its_game_also_for_an_admin() {
        User ines = userRepository.save(User.builder().email("ines@ucsb.edu").fullName("Ines Instructor").build());
        long briefing = saveBriefing();
        setOwner(briefing, ines.getId());

        assertEquals(("Consent briefing %d is owned by Ines Instructor, and game \"Chem Cows\" by owner@example.org."
                        + " A briefing must have the same owner as its game."
                        + " Choose a briefing of owner@example.org, or duplicate this one as owner@example.org.")
                        .formatted(briefing),
                refusal(() -> service.chooseBriefing(game, briefing, owner, true)));
        assertFree(briefing);
        assertNull(game.getConsentBriefingId());

        game.setOwnerId(null);
        assertEquals("Game \"Chem Cows\" has no owner, so it can't get a consent briefing."
                        + " Give the game an owner first, on the List Games page.",
                refusal(() -> service.chooseBriefing(game, briefing, owner, true)));

        // an owner whose account is gone
        game.setOwnerId(-1L);
        assertTrue(refusal(() -> service.chooseBriefing(game, briefing, owner, true)).startsWith(
                "Consent briefing %d is owned by Ines Instructor, and game \"Chem Cows\" by the user with id -1."
                        .formatted(briefing)));
    }

    private void setOwner(long briefing, long ownerId) {
        ConsentBriefing saved = find(briefing);
        saved.setOwnerId(ownerId);
        briefingRepository.save(saved);
    }

    @Test
    void the_briefings_of_a_game_follow_its_owner_the_others_do_not() {
        long earlier = attachNew(game);
        long active = attachNew(game);
        long elsewhere = attachNew(otherGame);
        long free = saveBriefing();
        User ines = userRepository.save(User.builder().email("ines@ucsb.edu").build());

        game.setOwnerId(ines.getId());
        service.giveOwnerOfGame(game);

        assertEquals(ines.getId(), find(earlier).getOwnerId());
        assertEquals(ines.getId(), find(active).getOwnerId());
        assertEquals(owner, find(elsewhere).getOwnerId());
        assertEquals(owner, find(free).getOwnerId());

        // a game from before owners existed has none to give
        game.setOwnerId(null);
        service.giveOwnerOfGame(game);
        assertEquals(ines.getId(), find(active).getOwnerId());
    }

    @Test
    void only_a_briefing_that_is_in_no_game_gets_another_owner() {
        long free = saveBriefing();
        long inGame = attachNew(game);
        User ines = userRepository.save(User.builder().email("ines@ucsb.edu").build());

        service.changeOwner(free, ines.getId());
        assertEquals(ines.getId(), find(free).getOwnerId());

        assertEquals(("Consent briefing %d is in game \"Chem Cows\", so it has the owner of the game."
                        + " Change the owner of the game instead, or of its course if it is in one.").formatted(inGame),
                refusal(() -> service.changeOwner(inGame, ines.getId())));
        assertEquals(owner, find(inGame).getOwnerId());

        // The game was deleted, so there is no owner to follow.
        decide(inGame);
        gameRepository.deleteById(game.getId());
        service.changeOwner(inGame, ines.getId());
        assertEquals(ines.getId(), find(inGame).getOwnerId());

        assertThrows(EntityNotFoundException.class, () -> service.changeOwner(12345L, ines.getId()));
    }

    @Test
    void only_a_complete_briefing_can_be_attached() {
        long id = saveBriefing();
        ConsentBriefing briefing = briefingRepository.findById(id).get();
        String message = "Consent briefing %d is not complete, so it cannot be attached to a game.".formatted(id);
        Runnable choose = () -> service.chooseBriefing(game, id, owner, false);

        for (ConsentElement element : elements(briefing.getContent())) {
            element.setText("  ");
            assertEquals(message, refusal(choose));
            element.setNotApplicable(true);
            assertTrue(briefing.getContent().isComplete());
            element.setText("text");
            element.setNotApplicable(false);
        }
        ConsentElement element1 = briefing.getContent().getElement1();
        briefing.getContent().setElement1(null);
        assertEquals(message, refusal(choose));
        briefing.getContent().setElement1(element1);
        briefing.getContent().setTitle(" ");
        assertEquals(message, refusal(choose));
        ConsentBriefingContent content = briefing.getContent();
        briefing.setContent(null);
        assertEquals(message, refusal(choose));
        briefing.setContent(content);
        content.setTitle("Title");
        assertDoesNotThrow(choose::run);
    }

    @Test
    void a_briefing_that_does_not_exist_is_not_found() {
        assertThrows(EntityNotFoundException.class, () -> service.chooseBriefing(game, 12345L, owner, true));
        assertThrows(EntityNotFoundException.class, () -> service.detach(game, 12345L));
    }

    @Test
    void choosing_none_takes_the_briefing_off_the_game_if_nobody_has_decided() {
        long first = attachNew(game);
        long second = attachNew(game);

        service.chooseBriefing(game, null, owner, false);

        assertNull(game.getConsentBriefingId());
        assertFree(second);
        assertAttached(game, first);

        service.chooseBriefing(otherGame, second, owner, false);
        assertAttached(otherGame, second);
    }

    @Test
    void choosing_none_keeps_a_briefing_that_a_player_decided_about_and_it_can_be_chosen_again() {
        long briefing = attachNew(game);
        decide(briefing);

        service.chooseBriefing(game, null, owner, false);
        assertNull(game.getConsentBriefingId());
        assertAttached(game, briefing);

        // whoever owns it, because it is this game's briefing already
        service.chooseBriefing(game, briefing, owner + 1, false);
        assertEquals(briefing, game.getConsentBriefingId());
    }

    @Test
    void an_earlier_briefing_cannot_be_chosen_again() {
        long first = attachNew(game);
        long second = attachNew(game);

        assertEquals("Consent briefing %d is an earlier one of this game,".formatted(first)
                        + " and the game can only ask about the newest one."
                        + " To use the earlier text again, duplicate the briefing and choose the copy.",
                refusal(() -> service.chooseBriefing(game, first, owner, true)));
        assertEquals(second, game.getConsentBriefingId());
    }

    @Test
    void a_game_can_stop_asking_and_ask_again_about_its_newest_briefing() {
        attachNew(game);
        long second = attachNew(game);
        attachNew(otherGame);

        service.stopAsking(game);
        assertNull(game.getConsentBriefingId());
        assertAttached(game, second);

        service.askAgain(game);
        assertEquals(second, game.getConsentBriefingId());
    }

    @Test
    void a_game_without_briefings_cannot_ask_again() {
        attachNew(otherGame);

        assertEquals("Game \"Chem Cows\" has no consent briefing.", refusal(() -> service.askAgain(game)));
        assertNull(game.getConsentBriefingId());
    }

    @Test
    void after_the_active_briefing_is_detached_the_one_before_it_is_active() {
        long first = attachNew(game);
        long second = attachNew(game);
        long third = attachNew(game);
        decide(first);

        service.detach(game, third);
        assertFree(third);
        assertEquals(second, game.getConsentBriefingId());

        service.detach(game, second);
        assertFree(second);
        assertEquals(first, game.getConsentBriefingId());
        assertAttached(game, first);
    }

    @Test
    void detaching_the_only_briefing_leaves_none() {
        long briefing = attachNew(game);

        service.detach(game, briefing);

        assertFree(briefing);
        assertNull(game.getConsentBriefingId());
    }

    @Test
    void detaching_a_briefing_that_is_not_active_changes_nothing_else() {
        long first = attachNew(game);
        long second = attachNew(game);

        service.detach(game, first);
        assertFree(first);
        assertEquals(second, game.getConsentBriefingId());

        // and a game that has stopped asking does not start again
        long third = attachNew(game);
        service.stopAsking(game);
        service.detach(game, third);
        assertFree(third);
        assertNull(game.getConsentBriefingId());
    }

    @Test
    void a_briefing_stays_with_the_game_once_a_player_has_decided() {
        long briefing = attachNew(game);
        decide(briefing);

        assertEquals("Consent briefing %d stays with game \"Chem Cows\",".formatted(briefing)
                        + " because a player has already decided about it."
                        + " The game can stop asking players instead.",
                refusal(() -> service.detach(game, briefing)));
        assertEquals(briefing, game.getConsentBriefingId());
        assertAttached(game, briefing);
    }

    @Test
    void only_a_briefing_of_this_game_can_be_detached() {
        long theirs = attachNew(otherGame);
        long free = saveBriefing();

        assertEquals("Consent briefing %d is not attached to game \"Chem Cows\".".formatted(theirs),
                refusal(() -> service.detach(game, theirs)));
        assertEquals("Consent briefing %d is not attached to game \"Chem Cows\".".formatted(free),
                refusal(() -> service.detach(game, free)));
        assertAttached(otherGame, theirs);
    }

    @Test
    void deleting_a_game_frees_only_its_briefings_that_nobody_decided_about() {
        long decided = attachNew(game);
        decide(decided);
        long undecided = attachNew(game);
        long theirs = attachNew(otherGame);

        service.releaseUndecided(game.getId());

        assertAttached(game, decided);
        assertFree(undecided);
        assertAttached(otherGame, theirs);
    }
}
