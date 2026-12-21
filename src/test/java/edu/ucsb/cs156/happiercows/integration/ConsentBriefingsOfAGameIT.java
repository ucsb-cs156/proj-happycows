package edu.ucsb.cs156.happiercows.integration;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.ConsentElement;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentDecisionRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// A consent briefing belongs to at most one game, and stays there once a player
// has decided about it (see issue #503). The rules are tested one by one in
// ConsentBriefingServiceTests. These tests follow them through the endpoints
// that the pages use, for an instructor and a player.
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // A request that waits for another one must not give up too soon
        properties = "spring.datasource.url=jdbc:h2:mem:${random.uuid};LOCK_TIMEOUT=10000")
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class ConsentBriefingsOfAGameIT {

    private static final String OWNER = "owner@example.org";
    private static final String PAT = "pat@example.org";
    private static final String SAM = "sam@example.org";

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired GameRepository gameRepository;
    @Autowired ConsentBriefingRepository briefingRepository;
    @Autowired ConsentDecisionRepository decisionRepository;
    @Autowired PlatformTransactionManager transactionManager;

    private User owner;
    private User pat;
    private long game;
    private long otherGame;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(User.builder().email(OWNER).instructor(true).build());
        pat = userRepository.save(User.builder().email(PAT).build());
        userRepository.save(User.builder().email(SAM).build());
        game = saveGame("Chem Cows");
        otherGame = saveGame("Bio Cows");
    }

    private long saveGame(String name) {
        return gameRepository.save(Game.builder().name(name).ownerId(owner.getId())
                .startingDate(LocalDateTime.now().minusDays(1))
                .lastDate(LocalDateTime.now().plusDays(1)).build()).getId();
    }

    private long saveBriefing() {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(owner.getId());
        ConsentBriefingContent content = briefing.getContent();
        content.setTitle("Study");
        List.of(content.getElement1(), content.getElement2(), content.getElement3(), content.getElement4(),
                content.getElement5(), content.getElement6(), content.getElement7(), content.getElement8(),
                content.getElement9()).forEach((ConsentElement element) -> element.setText("text"));
        return briefingRepository.save(briefing).getId();
    }

    private ResultActions as(String email, MockHttpServletRequestBuilder request) throws Exception {
        // Whether the user is an instructor comes from the database
        return mockMvc.perform(request.with(csrf()).with(oauth2Login()
                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                })));
    }

    // What the page for editing a game sends
    private ResultActions choose(long gameId, Long briefing) throws Exception {
        return as(OWNER, put("/api/game/update?id=" + gameId).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Edited", "cowPrice": 1, "milkPrice": 1, "startingBalance": 10, "degradationRate": 0.1,
                 "capacityPerUser": 10, "carryingCapacity": 10, "showLeaderboard": false, "showChat": false,
                 "startingDate": "%s", "lastDate": "%s", "consentBriefingId": %s}
                """.formatted(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), briefing)));
    }

    private ResultActions decide(String email, long briefing) throws Exception {
        return decide(email, briefing, true);
    }

    private ResultActions decide(String email, long briefing, boolean agreed) throws Exception {
        return as(email, post("/api/consent-decisions").contentType(MediaType.APPLICATION_JSON).content("""
                {"gameId": %d, "consentBriefingId": %d, "agreed": %s, "fullName": "Signed"}
                """.formatted(game, briefing, agreed)));
    }

    private String whatTheOwnerSees() throws Exception {
        return as(OWNER, get("/api/game/consent-briefings?gameId=" + game)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions join(String email) throws Exception {
        return as(email, post("/api/game/join?gameId=" + game));
    }

    private void joinIsRefusedUntilADecision(String email) throws Exception {
        join(email).andExpect(jsonPath("$.type").value("ConsentDecisionRequiredException"));
    }

    private ResultActions detach(long briefing) throws Exception {
        return as(OWNER, delete("/api/game/consent-briefings?gameId=%d&briefingId=%d".formatted(game, briefing)));
    }

    private Long activeBriefing() {
        return gameRepository.findById(game).get().getConsentBriefingId();
    }

    private Long gameOf(long briefing) {
        return briefingRepository.findById(briefing).get().getGameId();
    }

    @Test
    public void a_briefing_follows_the_rules_from_its_first_game_to_its_last() throws Exception {
        long first = saveBriefing();
        choose(game, first).andExpect(status().isNoContent());
        assertEquals(first, activeBriefing());
        assertEquals(game, gameOf(first));

        // one game only
        choose(otherGame, first).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("A briefing can be in only one game.")));

        // the first decision fixes it to the game
        joinIsRefusedUntilADecision(PAT);
        decide(PAT, first).andExpect(status().isOk());
        join(PAT).andExpect(status().isOk());
        detach(first).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("a player has already decided")));

        // the game gets another one by mistake, and then the first one is active again
        long mistake = saveBriefing();
        choose(game, mistake).andExpect(status().isNoContent());
        assertEquals(mistake, activeBriefing());
        assertEquals(game, gameOf(first));
        detach(mistake).andExpect(status().isOk());
        assertEquals(first, activeBriefing());
        assertNull(gameOf(mistake));
        join(PAT).andExpect(status().isOk());

        // while the game does not ask, everybody can join
        joinIsRefusedUntilADecision(SAM);
        as(OWNER, put("/api/game/consent-briefings/stop?gameId=" + game)).andExpect(status().isOk());
        join(SAM).andExpect(status().isOk());
        assertEquals(game, gameOf(first));
        as(OWNER, put("/api/game/consent-briefings/ask?gameId=" + game)).andExpect(status().isOk());
        assertEquals(first, activeBriefing());

        // the other one can still be used, and is free again when that game is deleted
        choose(otherGame, mistake).andExpect(status().isNoContent());
        as(OWNER, delete("/api/game?id=" + otherGame)).andExpect(status().isOk());
        assertNull(gameOf(mistake));
        as(OWNER, delete("/api/game?id=" + game)).andExpect(status().isOk());
        assertEquals(game, gameOf(first));
        as(OWNER, delete("/api/consent-briefings/" + first)).andExpect(status().isConflict());
        as(OWNER, delete("/api/consent-briefings/" + mistake)).andExpect(status().isOk());
    }

    // See issue #506
    @Test
    public void the_owner_sees_who_has_decided_and_nothing_that_depends_on_what() throws Exception {
        userRepository.save(User.builder().email("other@example.org").instructor(true).build());
        join(SAM).andExpect(status().isOk());
        long briefing = saveBriefing();
        choose(game, briefing).andExpect(status().isNoContent());
        as(OWNER, get("/api/game/consent-briefings?gameId=" + game)).andExpect(status().isOk())
                .andExpect(jsonPath("$.briefings[0].active").value(true))
                .andExpect(jsonPath("$.briefings[0].detachable").value(true))
                .andExpect(jsonPath("$.briefings[0].decided").isEmpty())
                .andExpect(jsonPath("$.notDecided").value(SAM));

        decide(PAT, briefing, true).andExpect(status().isOk());

        String afterYes = whatTheOwnerSees();
        as(OWNER, get("/api/game/consent-briefings?gameId=" + game))
                .andExpect(jsonPath("$.briefings[0].detachable").value(false))
                .andExpect(jsonPath("$.briefings[0].decided").value(PAT));
        decide(PAT, briefing, false).andExpect(status().isOk());
        assertEquals(afterYes, whatTheOwnerSees());
        assertFalse(afterYes.contains("agreed"), afterYes);
        assertFalse(afterYes.contains("Signed"), afterYes);

        as(PAT, get("/api/game/consent-briefings?gameId=" + game)).andExpect(status().isForbidden());
        as("other@example.org", get("/api/game/consent-briefings?gameId=" + game)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("GameManagementDeniedException"));
    }

    @Test
    public void a_briefing_can_be_attached_to_a_new_game() throws Exception {
        long briefing = saveBriefing();

        String created = as(OWNER, post("/api/game/new").contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "New", "cowPrice": 1, "milkPrice": 1, "startingBalance": 10, "degradationRate": 0.1,
                 "capacityPerUser": 10, "carryingCapacity": 10, "showLeaderboard": false, "showChat": false,
                 "startingDate": "2026-01-01T00:00:00", "lastDate": "2026-02-01T00:00:00", "consentBriefingId": %d}
                """.formatted(briefing)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentBriefingId").value(briefing))
                .andReturn().getResponse().getContentAsString();

        assertTrue(created.contains("\"id\":" + gameOf(briefing) + ","), created);
        assertEquals(briefing, gameRepository.findById(gameOf(briefing)).get().getConsentBriefingId());
    }

    // The game stays locked while a decision is saved. So whoever detaches the
    // briefing at that moment waits, and is then told about the decision.
    @Test
    public void a_briefing_cannot_be_detached_while_a_player_is_deciding() throws Exception {
        long briefing = saveBriefing();
        choose(game, briefing).andExpect(status().isNoContent());

        CompletableFuture<Integer> detachment = new TransactionTemplate(transactionManager).execute(transaction -> {
            // as ConsentDecisionService does
            gameRepository.findForUpdate(game);
            decisionRepository.save(ConsentDecision.builder().userId(pat.getId()).gameId(game)
                    .consentBriefingId(briefing).agreed(true).fullName("Pat").decidedAt(Instant.now()).build());

            CompletableFuture<Integer> request = CompletableFuture.supplyAsync(() -> {
                try {
                    return detach(briefing).andReturn().getResponse().getStatus();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            Assertions.assertThrows(TimeoutException.class, () -> request.get(500, TimeUnit.MILLISECONDS),
                    "The request should wait until the decision is saved");
            return request;
        });

        assertEquals(400, detachment.get(10, TimeUnit.SECONDS));
        assertEquals(game, gameOf(briefing));
        assertFalse(activeBriefing() == null);
    }
}
