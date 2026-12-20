package edu.ucsb.cs156.happiercows.controllers;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.errors.JobAccessDeniedException;
import edu.ucsb.cs156.happiercows.jobs.InstructorReportJobFactory;
import edu.ucsb.cs156.happiercows.jobs.InstructorReportJobSingleGameFactory;
import edu.ucsb.cs156.happiercows.jobs.MilkTheCowsJobFactory;
import edu.ucsb.cs156.happiercows.jobs.MilkTheCowsJobFactoryInd;
import edu.ucsb.cs156.happiercows.jobs.RecordGameStatsJobFactory;
import edu.ucsb.cs156.happiercows.jobs.SetCowHealthJobFactory;
import edu.ucsb.cs156.happiercows.jobs.UpdateCowHealthJobFactory;
import edu.ucsb.cs156.happiercows.jobs.UpdateCowHealthJobFactoryInd;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import edu.ucsb.cs156.happiercows.services.JobAccessService;
import edu.ucsb.cs156.jobs.entities.Job;
import edu.ucsb.cs156.jobs.services.JobService;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Tests for this app's JobsController: launching jobs. The generic endpoints (list, paginated,
 * logs, delete) belong to the lib-jobs library controller and are tested in the library. The
 * async execution path itself (queued -> running -> complete/error, live log visibility) is
 * proven once in the library's own JobsIntegrationTests, so these tests mock JobService rather
 * than exercising it for real.
 *
 * @see JobsController
 */
@Slf4j
@WebMvcTest(controllers = JobsController.class)
public class JobsControllerTests extends ControllerTestCase {

  // required for context load: JobsController extends ApiController, which
  // depends on CurrentUserService, which depends on this repository
  @MockBean UserRepository userRepository;

  // Who may manage which game, and see which job, is tested in
  // GameAccessServiceTests and JobAccessServiceTests
  @MockBean GameAccessService gameAccessService;

  @MockBean JobAccessService jobAccessService;

  @MockBean JobService jobService;

  @Autowired ObjectMapper objectMapper;

  @MockBean UpdateCowHealthJobFactory updateCowHealthJobFactory;

  @MockBean MilkTheCowsJobFactory milkTheCowsJobFactory;

  @MockBean SetCowHealthJobFactory setCowHealthJobFactory;

  @MockBean InstructorReportJobFactory instructorReportJobFactory;

  @MockBean InstructorReportJobSingleGameFactory instructorReportJobSingleGameFactory;

  @MockBean MilkTheCowsJobFactoryInd milkTheCowsJobFactoryInd;

  @MockBean UpdateCowHealthJobFactoryInd updateCowHealthJobFactoryInd;

  @MockBean RecordGameStatsJobFactory recordGameStatsJobFactory;

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_test_job() throws Exception {
    // arrange
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/testjob?fail=false&sleepMs=2000").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    Job jobReturned = objectMapper.readValue(responseString, Job.class);
    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_test_job_that_fails() throws Exception {
    // arrange
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/testjob?fail=true&sleepMs=4000").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    Job jobReturned = objectMapper.readValue(responseString, Job.class);
    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_milk_the_cows_job() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/milkthecowjob").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_milk_the_cows_individual_job() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/milkthecowjobsinglegame?gameId=1").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_instructor_report_job() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/instructorreport").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_update_cow_health_job() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/updatecowhealth").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_update_cow_health_job_individual() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(
                post("/api/jobs/launch/updatecowhealthsinglegame?gameId=1").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_set_cow_health_job() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/setcowhealth?gameID=1&health=20").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_instructor_report_single_game_job() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(
                post("/api/jobs/launch/instructorreportsinglegame?gameId=1").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_launch_set_cow_health_job_with_invalid_parameter() throws Exception {
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/setcowhealth?gameID=1&health=-1").with(csrf()))
            .andExpect(status().isBadRequest())
            .andReturn();
    assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

    response =
        mockMvc
            .perform(post("/api/jobs/launch/setcowhealth?gameID=1&health=101").with(csrf()))
            .andExpect(status().isBadRequest())
            .andReturn();
    assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_launch_test_job_with_invalid_parameter() throws Exception {
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/testjob?fail=false&sleepMs=-1").with(csrf()))
            .andExpect(status().isBadRequest())
            .andReturn();
    assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

    response =
        mockMvc
            .perform(post("/api/jobs/launch/testjob?fail=false&sleepMs=60001").with(csrf()))
            .andExpect(status().isBadRequest())
            .andReturn();
    assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_launch_set_cow_health_job_with_boundary_parameter() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // boundary are 0 and 100
    mockMvc
        .perform(post("/api/jobs/launch/setcowhealth?gameID=1&health=0").with(csrf()))
        .andExpect(status().isOk());

    mockMvc
        .perform(post("/api/jobs/launch/setcowhealth?gameID=1&health=100").with(csrf()))
        .andExpect(status().isOk());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_launch_test_job_with_boundary_parameter() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // boundary are 0 and 60000
    mockMvc
        .perform(post("/api/jobs/launch/testjob?fail=false&sleepMs=0").with(csrf()))
        .andExpect(status().isOk());

    mockMvc
        .perform(post("/api/jobs/launch/testjob?fail=false&sleepMs=60000").with(csrf()))
        .andExpect(status().isOk());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_launch_record_game_stats_job() throws Exception {
    Job job = Job.builder().id(1L).status("started").build();
    when(jobService.runAsJob(any())).thenReturn(job);

    // act
    MvcResult response =
        mockMvc
            .perform(post("/api/jobs/launch/recordgamestats").with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    String responseString = response.getResponse().getContentAsString();
    log.info("responseString={}", responseString);
    Job jobReturned = objectMapper.readValue(responseString, Job.class);

    assertNotNull(jobReturned.getStatus());
  }

  @WithMockUser(roles = {"USER", "INSTRUCTOR"})
  @ParameterizedTest
  @ValueSource(
      strings = {
        "milkthecowjobsinglegame?gameId=5",
        "updatecowhealthsinglegame?gameId=5",
        "setcowhealth?gameID=5&health=20",
        "instructorreportsinglegame?gameId=5"
      })
  public void instructor_can_launch_a_job_on_a_game_that_they_manage(String job) throws Exception {
    when(jobService.runAsJob(any())).thenReturn(Job.builder().id(1L).status("queued").build());

    mockMvc
        .perform(post("/api/jobs/launch/" + job).with(csrf()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("queued"));

    verify(gameAccessService).checkCanManageGame(any(), eq(5L));
  }

  @WithMockUser(roles = {"USER", "INSTRUCTOR"})
  @ParameterizedTest
  @ValueSource(
      strings = {
        "milkthecowjobsinglegame?gameId=6",
        "updatecowhealthsinglegame?gameId=6",
        "setcowhealth?gameID=6&health=20",
        "instructorreportsinglegame?gameId=6"
      })
  public void instructor_cannot_launch_a_job_on_another_game(String job) throws Exception {
    doThrow(new GameManagementDeniedException(6L))
        .when(gameAccessService)
        .checkCanManageGame(any(), eq(6L));

    mockMvc
        .perform(post("/api/jobs/launch/" + job).with(csrf()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("You cannot manage the game with id 6"));

    verify(jobService, never()).runAsJob(any());
  }

  @WithMockUser(roles = {"USER", "INSTRUCTOR"})
  @ParameterizedTest
  @ValueSource(
      strings = {
        "testjob?fail=false&sleepMs=0",
        "milkthecowjob",
        "updatecowhealth",
        "instructorreport",
        "recordgamestats"
      })
  public void instructor_cannot_launch_a_job_on_every_game_or_no_game(String job) throws Exception {
    mockMvc
        .perform(post("/api/jobs/launch/" + job).with(csrf()))
        .andExpect(status().isForbidden());

    verify(jobService, never()).runAsJob(any());
  }

  @WithMockUser(roles = {"USER"})
  @ParameterizedTest
  @ValueSource(
      strings = {
        "milkthecowjobsinglegame?gameId=5",
        "updatecowhealthsinglegame?gameId=5",
        "setcowhealth?gameID=5&health=20",
        "instructorreportsinglegame?gameId=5"
      })
  public void player_cannot_launch_a_job(String job) throws Exception {
    mockMvc
        .perform(post("/api/jobs/launch/" + job).with(csrf()))
        .andExpect(status().isForbidden());

    verify(jobService, never()).runAsJob(any());
  }

  @WithMockUser(roles = {"USER", "INSTRUCTOR"})
  @Test
  public void instructor_can_get_their_jobs_newest_first_with_a_preview_of_each_log()
      throws Exception {
    Pageable pageable = PageRequest.of(2, 10, Sort.Direction.DESC, "id");
    when(jobAccessService.getJobsUserCanSee(any(), eq(pageable)))
        .thenReturn(
            new PageImpl<>(
                List.of(Job.builder().id(8L).build(), Job.builder().id(7L).build()), pageable, 22));
    when(jobService.getJobLogPreview(8L)).thenReturn("end of log 8");
    when(jobService.getJobLogPreview(7L)).thenReturn("end of log 7");

    mockMvc
        .perform(get("/api/jobs/mine/paginated?page=2&pageSize=10"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalPages").value(3))
        .andExpect(jsonPath("$.content[0].id").value(8))
        .andExpect(jsonPath("$.content[0].log").value("end of log 8"))
        .andExpect(jsonPath("$.content[1].id").value(7))
        .andExpect(jsonPath("$.content[1].log").value("end of log 7"));
  }

  @WithMockUser(roles = {"USER", "INSTRUCTOR"})
  @Test
  public void instructor_can_get_the_whole_log_of_their_job() throws Exception {
    when(jobService.getJobLogs(8L)).thenReturn("line 1\nline 2");

    mockMvc
        .perform(get("/api/jobs/mine/logs/8"))
        .andExpect(status().isOk())
        .andExpect(content().string("line 1\nline 2"));

    verify(jobAccessService).checkCanSeeJob(any(), eq(8L));
  }

  @WithMockUser(roles = {"USER", "INSTRUCTOR"})
  @Test
  public void instructor_cannot_get_the_log_of_another_job() throws Exception {
    doThrow(new JobAccessDeniedException(9L))
        .when(jobAccessService)
        .checkCanSeeJob(any(), eq(9L));

    mockMvc
        .perform(get("/api/jobs/mine/logs/9"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("You cannot see the job with id 9"));

    verify(jobService, never()).getJobLogs(any());
  }

  @WithMockUser(roles = {"USER"})
  @ParameterizedTest
  @ValueSource(strings = {"paginated?page=0&pageSize=10", "logs/8"})
  public void player_cannot_see_jobs(String url) throws Exception {
    mockMvc.perform(get("/api/jobs/mine/" + url)).andExpect(status().isForbidden());

    verifyNoInteractions(jobAccessService);
  }
}
