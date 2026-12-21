package edu.ucsb.cs156.happiercows.integration;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.ObjectMapper;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Report;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ReportRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.jobs.entities.Job;
import edu.ucsb.cs156.jobs.repositories.JobsRepository;

// An instructor can run jobs and use reports on their own games only (see issue
// #439). The unit tests mock the job service, so only this shows that a job that
// was launched knows who started it and which game it is for.
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class InstructorJobsAndReportsIT {

    private static final String OWNER = "owner@example.org";
    private static final String OTHER = "other@example.org";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository userRepository;
    @Autowired GameRepository gameRepository;
    @Autowired FarmerRepository farmerRepository;
    @Autowired ReportRepository reportRepository;
    @Autowired JobsRepository jobsRepository;

    private User other;
    private Game game;

    @BeforeEach
    void setUp() {
        User owner = userRepository.save(
                User.builder().email(OWNER).fullName("Game Owner").instructor(true).build());
        other = userRepository.save(
                User.builder().email(OTHER).fullName("Other Instructor").instructor(true).build());
        game = gameRepository.save(Game.builder()
                .name("Owner's game")
                .ownerId(owner.getId())
                .startingDate(LocalDateTime.now().minusDays(1))
                .lastDate(LocalDateTime.now().plusDays(1))
                .build());

        User player = userRepository.save(
                User.builder().email("player@example.org").fullName("Pat Player").build());
        farmerRepository.save(Farmer.builder().user(player).game(game).username("Pat Player")
                .totalWealth(100).numOfCows(0).cowHealth(100).build());
    }

    private ResultActions as(String email, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(csrf()).with(oauth2Login()
                .authorities(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_INSTRUCTOR"))
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                })));
    }

    // Jobs run on a thread of their own
    private long runJobAsOwner(String job) throws Exception {
        String launched = as(OWNER, post("/api/jobs/launch/" + job)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readValue(launched, Job.class).getId();

        for (int i = 0; i < 100 && !"complete".equals(jobsRepository.findById(id).get().getStatus()); i++) {
            Thread.sleep(100);
        }
        assertEquals("complete", jobsRepository.findById(id).get().getStatus());
        return id;
    }

    @Test
    public void an_instructor_sees_the_job_that_they_ran_and_another_instructor_does_not() throws Exception {
        long id = runJobAsOwner("setcowhealth?health=50&gameID=" + game.getId());

        as(OWNER, get("/api/jobs/mine/paginated?page=0&pageSize=10")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].log").value(containsString("Cow health has been set!")));
        as(OWNER, get("/api/jobs/mine/logs/" + id)).andExpect(status().isOk())
                .andExpect(content().string(containsString("User: Pat Player")));

        as(OTHER, get("/api/jobs/mine/paginated?page=0&pageSize=10")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        as(OTHER, get("/api/jobs/mine/logs/" + id)).andExpect(status().isForbidden());
    }

    @Test
    public void only_the_new_owner_of_a_game_can_see_its_jobs() throws Exception {
        long id = runJobAsOwner("setcowhealth?health=50&gameID=" + game.getId());

        game.setOwnerId(other.getId());
        gameRepository.save(game);

        as(OWNER, get("/api/jobs/mine/paginated?page=0&pageSize=10")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        as(OWNER, get("/api/jobs/mine/logs/" + id)).andExpect(status().isForbidden());

        // The new owner didn't start this job
        as(OTHER, get("/api/jobs/mine/paginated?page=0&pageSize=10")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id));
        as(OTHER, get("/api/jobs/mine/logs/" + id)).andExpect(status().isOk())
                .andExpect(content().string(containsString("User: Pat Player")));
    }

    @Test
    public void an_instructor_cannot_run_a_job_on_another_game_or_every_game() throws Exception {
        as(OTHER, post("/api/jobs/launch/milkthecowjobsinglegame?gameId=" + game.getId()))
                .andExpect(status().isForbidden());
        as(OTHER, post("/api/jobs/launch/milkthecowjob")).andExpect(status().isForbidden());

        assertEquals(0, jobsRepository.count());
    }

    // These come from the lib-jobs library, and show the jobs on every game
    @Test
    public void an_instructor_cannot_use_the_job_list_for_admins() throws Exception {
        long id = runJobAsOwner("milkthecowjobsinglegame?gameId=" + game.getId());

        for (String url : new String[] {"all", "paginated?page=0&pageSize=10", "logs/" + id, "logs/" + id + "/tail"}) {
            as(OWNER, get("/api/jobs/" + url)).andExpect(status().isForbidden());
        }
        as(OWNER, delete("/api/jobs/all")).andExpect(status().isForbidden());
    }

    @Test
    public void only_the_owner_of_a_game_can_use_its_reports() throws Exception {
        runJobAsOwner("instructorreportsinglegame?gameId=" + game.getId());
        Report report = reportRepository.findAllByGameId(game.getId()).iterator().next();

        as(OTHER, get("/api/reports/managed")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        for (String url : new String[] {"byReportId", "lines", "download"}) {
            as(OTHER, get("/api/reports/" + url + "?reportId=" + report.getId())).andExpect(status().isForbidden());
        }
        as(OTHER, delete("/api/reports?reportId=" + report.getId())).andExpect(status().isForbidden());

        as(OWNER, get("/api/reports/managed")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(report.getId()));
        as(OWNER, get("/api/reports/lines?reportId=" + report.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("Pat Player"));
        as(OWNER, delete("/api/reports?reportId=" + report.getId())).andExpect(status().isOk());
        assertTrue(reportRepository.findById(report.getId()).isEmpty());
    }
}
