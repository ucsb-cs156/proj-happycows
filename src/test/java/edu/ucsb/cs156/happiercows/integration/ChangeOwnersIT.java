package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;

// Changing owners cannot leave a game and its course with different owners
// (see issue #479). OwnersControllerTests mocks the repositories and the rule;
// this uses the real ones, and a real database.
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Import(TestConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class ChangeOwnersIT {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    CourseRepository courseRepository;

    @Autowired
    GameRepository gameRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ConsentBriefingRepository consentBriefingRepository;

    private User ada;
    private User ben;
    private Course course;
    private Game game;
    private Game secondGame;
    private Game gameInNoCourse;

    @BeforeEach
    public void setUp() {
        ada = saveInstructor("Ada");
        ben = saveInstructor("Ben");
        course = courseRepository.save(Course.builder()
                .code("CHEM 123").name("Cows").term("F26").ownerId(ada.getId()).build());
        game = saveGame("Chem Cows", course.getId());
        secondGame = saveGame("More Chem Cows", course.getId());
        gameInNoCourse = saveGame("Free Cows", null);
    }

    private User saveInstructor(String name) {
        return userRepository.save(User.builder()
                .fullName(name).email(name.toLowerCase() + "@ucsb.edu").instructor(true).build());
    }

    private Game saveGame(String name, Long courseId) {
        return gameRepository.save(Game.builder()
                .name(name)
                .courseId(courseId)
                .ownerId(ada.getId())
                .startingDate(LocalDateTime.parse("2026-01-01T00:00:00"))
                .lastDate(LocalDateTime.parse("2026-12-31T00:00:00"))
                .build());
    }

    private void assertOwners(User ofCourse, User ofGame, User ofSecondGame, User ofGameInNoCourse) {
        assertEquals(ofCourse.getId(), courseRepository.findById(course.getId()).get().getOwnerId());
        assertEquals(ofGame.getId(), gameRepository.findById(game.getId()).get().getOwnerId());
        assertEquals(ofSecondGame.getId(), gameRepository.findById(secondGame.getId()).get().getOwnerId());
        assertEquals(ofGameInNoCourse.getId(),
                gameRepository.findById(gameInNoCourse.getId()).get().getOwnerId());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void changing_the_owner_of_a_course_changes_the_owner_of_its_games_only() throws Exception {
        mockMvc.perform(put("/api/admin/owners/course?courseId=%d&ownerId=%d"
                        .formatted(course.getId(), ben.getId())).with(csrf()))
                .andExpect(status().isOk());

        assertOwners(ben, ben, ben, ada);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void a_game_in_a_course_cannot_get_an_owner_who_does_not_own_the_course() throws Exception {
        mockMvc.perform(put("/api/admin/owners/game?gameId=%d&ownerId=%d"
                        .formatted(game.getId(), ben.getId())).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Game \"Chem Cows\" is in course CHEM 123 - Cows (F26), which is owned by Ada,"
                                + " and they must have the same owner."
                                + " Change the owner of the course instead,"
                                + " or first edit the game and set its course to No Course."));

        assertOwners(ada, ada, ada, ada);
    }

    private long saveBriefing(Game in) {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(ada.getId());
        if (in != null) {
            briefing.setGameId(in.getId());
            briefing.setAttachedAt(Instant.now());
        }
        return consentBriefingRepository.save(briefing).getId();
    }

    private Long ownerOf(long briefing) {
        return consentBriefingRepository.findById(briefing).get().getOwnerId();
    }

    // See issue #504
    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void the_briefings_of_a_game_follow_the_owner_of_the_game_and_of_its_course() throws Exception {
        // each game has an earlier briefing and the active one
        long earlier = saveBriefing(game);
        long inGame = saveBriefing(game);
        makeActive(game, inGame);
        long earlierInNoCourse = saveBriefing(gameInNoCourse);
        long inGameInNoCourse = saveBriefing(gameInNoCourse);
        makeActive(gameInNoCourse, inGameInNoCourse);
        long free = saveBriefing(null);

        mockMvc.perform(put("/api/admin/owners/course?courseId=%d&ownerId=%d"
                        .formatted(course.getId(), ben.getId())).with(csrf()))
                .andExpect(status().isOk());
        assertEquals(List.of(ben.getId(), ben.getId(), ada.getId(), ada.getId(), ada.getId()),
                List.of(ownerOf(earlier), ownerOf(inGame), ownerOf(earlierInNoCourse), ownerOf(inGameInNoCourse),
                        ownerOf(free)));

        mockMvc.perform(put("/api/admin/owners/game?gameId=%d&ownerId=%d"
                        .formatted(gameInNoCourse.getId(), ben.getId())).with(csrf()))
                .andExpect(status().isOk());
        assertEquals(List.of(ben.getId(), ben.getId()), List.of(ownerOf(earlierInNoCourse), ownerOf(inGameInNoCourse)));

        // only a briefing in no game can be given to somebody else
        mockMvc.perform(put("/api/admin/owners/briefing?briefingId=%d&ownerId=%d"
                        .formatted(earlier, ada.getId())).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Consent briefing %d is in game \"Chem Cows\", so it has the owner of the game.".formatted(earlier)
                                + " Change the owner of the game instead, or of its course if it is in one."));
        mockMvc.perform(put("/api/admin/owners/briefing?briefingId=%d&ownerId=%d"
                        .formatted(free, ben.getId())).with(csrf()))
                .andExpect(status().isOk());
        assertEquals(List.of(ben.getId(), ben.getId(), ben.getId()),
                List.of(ownerOf(earlier), ownerOf(inGame), ownerOf(free)));
    }

    private void makeActive(Game in, long briefing) {
        Game saved = gameRepository.findById(in.getId()).get();
        saved.setConsentBriefingId(briefing);
        gameRepository.save(saved);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void a_game_in_no_course_can_get_any_owner() throws Exception {
        mockMvc.perform(put("/api/admin/owners/game?gameId=%d&ownerId=%d"
                        .formatted(gameInNoCourse.getId(), ben.getId())).with(csrf()))
                .andExpect(status().isOk());

        assertOwners(ada, ada, ada, ben);
    }
}
