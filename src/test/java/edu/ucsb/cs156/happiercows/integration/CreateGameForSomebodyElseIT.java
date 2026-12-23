package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentElement;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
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

// An admin can create a game for somebody else (see issue #499). The game,
// its course and its consent briefing must all have the same owner. This goes
// through the real endpoint, the real rules and a real database.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class CreateGameForSomebodyElseIT {

    private static final String ADMIN = "al@example.org";
    private static final String INES = "ines@example.org";

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired GameRepository gameRepository;
    @Autowired ConsentBriefingRepository briefingRepository;

    private User admin;
    private User ines;
    private User pat;
    private long course;

    @BeforeEach
    void setUp() {
        admin = userRepository.save(User.builder().email(ADMIN).fullName("Al Admin").admin(true).build());
        ines = userRepository.save(User.builder().email(INES).fullName("Ines Instructor").instructor(true).build());
        pat = userRepository.save(User.builder().email("pat@example.org").fullName("Pat Player").build());
        course = courseRepository.save(Course.builder()
                .code("CHEM 123").name("Cows").term("F26").ownerId(ines.getId()).build()).getId();
    }

    private long saveBriefing(User owner) {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(owner.getId());
        ConsentBriefingContent content = briefing.getContent();
        content.setTitle("Study");
        List.of(content.getElement1(), content.getElement2(), content.getElement3(), content.getElement4(),
                content.getElement5(), content.getElement6(), content.getElement7(), content.getElement8(),
                content.getElement9()).forEach((ConsentElement element) -> element.setText("text"));
        return briefingRepository.save(briefing).getId();
    }

    // What the Create Game page sends
    private ResultActions create(String email, Long ownerId, Long courseId, Long briefingId) throws Exception {
        // Whether the user is an admin or an instructor comes from the database
        return mockMvc.perform(post("/api/game/new").with(csrf()).with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                        .attributes(attributes -> {
                            attributes.put("email", email);
                            attributes.put("email_verified", true);
                        }))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Chem Cows", "cowPrice": 1, "milkPrice": 1, "startingBalance": 10,
                         "degradationRate": 0.1, "capacityPerUser": 10, "carryingCapacity": 10,
                         "showLeaderboard": false, "showChat": false, "startingDate": "%s", "lastDate": "%s",
                         "ownerId": %s, "courseId": %s, "consentBriefingId": %s}
                        """.formatted(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(9),
                        ownerId, courseId, briefingId)));
    }

    @Test
    void an_admin_creates_a_game_for_an_instructor_in_their_course_with_their_briefing() throws Exception {
        long briefing = saveBriefing(ines);

        create(ADMIN, ines.getId(), course, briefing).andExpect(status().isOk());

        Game game = gameRepository.findAll().iterator().next();
        assertEquals(List.of(ines.getId(), course, briefing),
                List.of(game.getOwnerId(), game.getCourseId(), game.getConsentBriefingId()));
        assertEquals(game.getId(), briefingRepository.findById(briefing).get().getGameId());
    }

    @Test
    void without_an_owner_the_game_is_the_admin_s_so_it_can_t_be_in_the_instructor_s_course() throws Exception {
        create(ADMIN, null, course, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("GameCourseOwnerMismatchException"));

        assertEquals(0, gameRepository.count());
    }

    @Test
    void the_game_of_an_instructor_can_t_get_a_briefing_of_the_admin() throws Exception {
        long briefing = saveBriefing(admin);

        create(ADMIN, ines.getId(), null, briefing)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Consent briefing %d is owned by Al Admin, and game \"Chem Cows\" by Ines Instructor.".formatted(briefing)
                                + " A briefing must have the same owner as its game."
                                + " Choose a briefing of Ines Instructor, or duplicate this one as Ines Instructor."));

        // the game was saved before the briefing was refused, and is gone again
        assertEquals(0, gameRepository.count());
    }

    @Test
    void an_admin_can_t_create_a_game_for_a_player() throws Exception {
        create(ADMIN, pat.getId(), null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Pat Player can't own a game, because they are not an instructor or an admin."
                                + " Choose another owner, or first make them an instructor on the Users page."));

        assertEquals(0, gameRepository.count());
    }

    @Test
    void an_instructor_can_t_create_a_game_for_somebody_else_but_can_for_themselves() throws Exception {
        create(INES, admin.getId(), null, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("GameOwnerChoiceDeniedException"));
        assertEquals(0, gameRepository.count());

        create(INES, ines.getId(), course, null).andExpect(status().isOk());
        assertEquals(ines.getId(), gameRepository.findAll().iterator().next().getOwnerId());
    }
}
