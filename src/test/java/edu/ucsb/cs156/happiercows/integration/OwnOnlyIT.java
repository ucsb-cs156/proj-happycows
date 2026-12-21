package edu.ucsb.cs156.happiercows.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Report;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ReportRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

// An admin can manage everything, but can ask for only what they own (#496)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class OwnOnlyIT {

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired GameRepository gameRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired ReportRepository reportRepository;
    @Autowired ConsentBriefingRepository consentBriefingRepository;

    @BeforeEach
    void setUp() {
        User admin = User.builder().email("admin@example.org").admin(true).build();
        User instructor = User.builder().email("instructor@example.org").instructor(true).build();
        saveOneOfEachOwnedBy(userRepository.save(admin));
        saveOneOfEachOwnedBy(userRepository.save(instructor));
        userRepository.save(User.builder().email("newadmin@example.org").admin(true).build());
    }

    private void saveOneOfEachOwnedBy(User owner) {
        courseRepository.save(Course.builder().code("CS156").name("Software").term("F26")
                .ownerId(owner.getId()).build());
        Game game = gameRepository.save(Game.builder().name("Game").ownerId(owner.getId())
                .startingDate(LocalDateTime.now()).lastDate(LocalDateTime.now().plusDays(1)).build());
        reportRepository.save(Report.builder().gameId(game.getId()).name("Game").build());
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(owner.getId());
        consentBriefingRepository.save(briefing);
    }

    private void assertCount(int expected, String email, String url) throws Exception {
        mockMvc.perform(get(url).with(oauth2Login().attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                })))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(expected));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/game/managedplus", "/api/course/managed", "/api/reports/managed", "/api/consent-briefings"})
    public void own_only_makes_a_difference_only_for_admins(String url) throws Exception {
        assertCount(2, "admin@example.org", url);
        assertCount(1, "admin@example.org", url + "?ownOnly=true");
        assertCount(0, "newadmin@example.org", url + "?ownOnly=true");

        assertCount(1, "instructor@example.org", url);
        assertCount(1, "instructor@example.org", url + "?ownOnly=true");
    }
}
