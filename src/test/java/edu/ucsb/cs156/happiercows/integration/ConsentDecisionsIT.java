package edu.ucsb.cs156.happiercows.integration;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;

// Each player's consent decisions, with the real endpoints and database (see
// issue #443). Above all, nobody but the player sees them: not the instructor
// who owns the game, and not in the JSON for users, farmers and games.
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class ConsentDecisionsIT {

    private static final String PLAYER = "pat@example.org";
    private static final String OWNER = "owner@example.org";
    private static final String ADMIN = "admin@example.org";
    private static final String SIGNATURE = "Patricia Q. Signature";

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired GameRepository gameRepository;
    @Autowired FarmerRepository farmerRepository;
    @Autowired ConsentBriefingRepository consentBriefingRepository;

    private User player;
    private Game game;
    private long briefing;

    @BeforeEach
    void setUp() {
        player = userRepository.save(User.builder().email(PLAYER).fullName("Pat Player").build());
        User owner = userRepository.save(
                User.builder().email(OWNER).fullName("Game Owner").instructor(true).build());
        userRepository.save(User.builder().email(ADMIN).fullName("Ada Admin").admin(true).build());
        briefing = saveBriefing(owner);
        game = gameRepository.save(Game.builder()
                .name("Chem Cows")
                .ownerId(owner.getId())
                .consentBriefingId(briefing)
                .startingDate(LocalDateTime.now().minusDays(1))
                .lastDate(LocalDateTime.now().plusDays(1))
                .build());
    }

    private long saveBriefing(User owner) {
        ConsentBriefing consentBriefing = new ConsentBriefing();
        consentBriefing.setOwnerId(owner.getId());
        consentBriefing.setLocked(true);
        consentBriefing.getContent().setTitle("May we use your data?");
        return consentBriefingRepository.save(consentBriefing).getId();
    }

    private ResultActions as(String email, MockHttpServletRequestBuilder request, String... roles) throws Exception {
        SimpleGrantedAuthority[] authorities = Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toArray(SimpleGrantedAuthority[]::new);
        return mockMvc.perform(request.with(csrf()).with(oauth2Login()
                .authorities(authorities)
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                })));
    }

    private ResultActions asPlayer(MockHttpServletRequestBuilder request) throws Exception {
        return as(PLAYER, request, "USER");
    }

    private ResultActions decide(long briefingId, boolean agreed) throws Exception {
        return asPlayer(post("/api/consent-decisions").contentType(MediaType.APPLICATION_JSON).content("""
                {"gameId": %d, "consentBriefingId": %d, "agreed": %b, "fullName": "%s"}
                """.formatted(game.getId(), briefingId, agreed, SIGNATURE)));
    }

    private ResultActions join() throws Exception {
        return asPlayer(post("/api/game/join?gameId=" + game.getId()));
    }

    @Test
    public void a_player_must_decide_before_joining_and_either_decision_will_do() throws Exception {
        join().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("ConsentDecisionRequiredException"));
        assertTrue(farmerRepository.findByGameIdAndUserId(game.getId(), player.getId()).isEmpty());

        decide(briefing, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.agreed").value(false))
                .andExpect(jsonPath("$.fullName").value(SIGNATURE));

        join().andExpect(status().isOk());
        assertTrue(farmerRepository.findByGameIdAndUserId(game.getId(), player.getId()).isPresent());
    }

    @Test
    public void nobody_else_sees_a_decision() throws Exception {
        decide(briefing, true).andExpect(status().isOk());
        join().andExpect(status().isOk());
        long id = game.getId();

        // the player sees their own decision
        asPlayer(get("/api/consent-decisions/mine")).andExpect(status().isOk())
                .andExpect(content().string(containsString(SIGNATURE)));

        // nobody else does, wherever they look
        as(OWNER, get("/api/consent-decisions/mine"), "USER", "INSTRUCTOR")
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        as(OWNER, get("/api/consent-decisions/mine?userId=" + player.getId()), "USER", "INSTRUCTOR")
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        as(ADMIN, get("/api/consent-decisions/mine?userId=" + player.getId()), "USER", "ADMIN")
                .andExpect(status().isOk()).andExpect(content().json("[]"));

        String[][] requests = {
                {OWNER, "/api/game/all"},
                {OWNER, "/api/game?id=" + id},
                {OWNER, "/api/game/consent-briefing?gameId=" + id},
                {OWNER, "/api/farmer/game/all?gameId=" + id},
                {OWNER, "/api/farmer?userId=" + player.getId() + "&gameId=" + id},
                {ADMIN, "/api/admin/users"},
                {ADMIN, "/api/farmer/game/all?gameId=" + id},
                {PLAYER, "/api/currentUser"},
                {PLAYER, "/api/farmer/forcurrentuser?gameId=" + id},
        };
        for (String[] request : requests) {
            String[] roles = switch (request[0]) {
                case OWNER -> new String[] {"USER", "INSTRUCTOR"};
                case ADMIN -> new String[] {"USER", "ADMIN"};
                default -> new String[] {"USER"};
            };
            as(request[0], get(request[1]), roles)
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString(SIGNATURE))))
                    .andExpect(content().string(not(containsString("agreed"))));
        }
    }

    @Test
    public void a_yes_must_be_for_the_briefing_now_but_a_no_is_always_possible_and_decisions_stay()
            throws Exception {
        decide(briefing, true).andExpect(status().isOk());
        join().andExpect(status().isOk());

        // the briefing is replaced while the player reads the old one
        long newBriefing = saveBriefing(userRepository.findByEmail(OWNER).get());
        game.setConsentBriefingId(newBriefing);
        game = gameRepository.save(game);
        decide(briefing, true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("ConsentBriefingChangedException"));

        // the game is hidden, and the player is taken out of it
        game.setHidden(true);
        game = gameRepository.save(game);
        as(OWNER, delete("/api/game/%d/users/%d".formatted(game.getId(), player.getId())), "USER", "INSTRUCTOR")
                .andExpect(status().isOk());
        decide(newBriefing, true).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("GameHiddenException"));

        // and yet the player can change their yes to a no
        decide(briefing, false).andExpect(status().isOk());

        // and after the game is deleted, the decisions are still there
        as(OWNER, delete("/api/game?id=" + game.getId()), "USER", "INSTRUCTOR").andExpect(status().isOk());
        decide(briefing, false).andExpect(status().isOk());
        asPlayer(get("/api/consent-decisions/mine")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].agreed").value(false))
                .andExpect(jsonPath("$[0].gameName").doesNotExist())
                .andExpect(jsonPath("$[0].consentBriefing.id").value(briefing))
                .andExpect(jsonPath("$[0].consentBriefing.content.title").value("May we use your data?"))
                .andExpect(jsonPath("$[2].agreed").value(true));
    }
}
