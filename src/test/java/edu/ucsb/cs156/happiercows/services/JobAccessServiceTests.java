package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.errors.JobAccessDeniedException;
import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.jobs.config.JobsAutoConfiguration;
import edu.ucsb.cs156.jobs.entities.Job;
import edu.ucsb.cs156.jobs.repositories.JobsRepository;
import edu.ucsb.cs156.jobs.services.JobUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Uses a real database, because the rule for the list of jobs is in a query. */
@DataJpaTest
@ImportAutoConfiguration(JobsAutoConfiguration.class)
@Import({JobAccessService.class, GameAccessService.class})
class JobAccessServiceTests {

    private static final PageRequest NEWEST_FIRST = PageRequest.of(0, 10, Sort.Direction.DESC, "id");

    @Autowired
    JobAccessService service;

    @Autowired
    JobsRepository jobsRepository;

    @Autowired
    GameRepository gameRepository;

    @Autowired
    UserRepository userRepository;

    @MockBean
    JobUserProvider jobUserProvider;

    private Long me;
    private Long somebodyElse;
    private CurrentUser instructor;

    private Game myGame;
    private Game myOtherGame;
    private Game theirGame;

    @BeforeEach
    void setUp() {
        me = userRepository.save(User.builder().email("me@example.org").build()).getId();
        somebodyElse = userRepository.save(User.builder().email("other@example.org").build()).getId();
        instructor = currentUser(me, "ROLE_USER", "ROLE_INSTRUCTOR");
        myGame = saveGame("mine", me);
        myOtherGame = saveGame("also mine", me);
        theirGame = saveGame("theirs", somebodyElse);
    }

    private Game saveGame(String name, Long ownerId) {
        return gameRepository.save(Game.builder().name(name).ownerId(ownerId)
                .startingDate(LocalDateTime.parse("2026-01-01T00:00:00"))
                .lastDate(LocalDateTime.parse("2026-02-01T00:00:00")).build());
    }

    private static CurrentUser currentUser(long id, String... roles) {
        return CurrentUser.builder().user(User.builder().id(id).build())
                .roles(Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList()).build();
    }

    private Long saveJob(Long startedBy, String scopeType, Long scopeId) {
        return jobsRepository.save(Job.builder().status("complete")
                .createdById(startedBy).scopeType(scopeType).scopeId(scopeId).build()).getId();
    }

    private static List<Long> ids(Page<Job> jobs) {
        return jobs.map(Job::getId).getContent();
    }

    @Test
    void an_instructor_sees_only_the_jobs_that_they_started_on_games_that_they_own() {
        Long first = saveJob(me, "game", myGame.getId());
        Long second = saveJob(me, "game", myOtherGame.getId());
        // the owner of this game has changed since
        saveJob(me, "game", theirGame.getId());
        // started by an admin
        saveJob(somebodyElse, "game", myGame.getId());
        // on every game: started by the schedule, or by this user when they were an admin
        saveJob(null, null, null);
        saveJob(me, null, null);
        // the id is not the id of a game
        saveJob(me, "course", myGame.getId());

        Page<Job> jobs = service.getJobsUserCanSee(instructor, NEWEST_FIRST);

        assertEquals(List.of(second, first), ids(jobs));
        assertEquals(2, jobs.getTotalElements());
    }

    @Test
    void the_jobs_come_in_pages() {
        Long first = saveJob(me, "game", myGame.getId());
        saveJob(me, "game", myGame.getId());

        Page<Job> lastPage = service.getJobsUserCanSee(instructor, PageRequest.of(1, 1, Sort.Direction.DESC, "id"));

        assertEquals(List.of(first), ids(lastPage));
        assertEquals(2, lastPage.getTotalPages());
    }

    @Test
    void an_instructor_without_games_sees_no_jobs() {
        Long newInstructor = userRepository.save(User.builder().email("new@example.org").build()).getId();
        saveJob(newInstructor, "game", myGame.getId());

        Page<Job> jobs = service.getJobsUserCanSee(currentUser(newInstructor, "ROLE_INSTRUCTOR"), NEWEST_FIRST);

        assertEquals(List.of(), ids(jobs));
    }

    @Test
    void an_instructor_can_see_a_job_that_they_started_on_their_game() {
        Long job = saveJob(me, "game", myGame.getId());

        assertDoesNotThrow(() -> service.checkCanSeeJob(instructor, job));
    }

    @Test
    void an_instructor_cannot_see_a_job_that_they_did_not_start() {
        Long startedByAdmin = saveJob(somebodyElse, "game", myGame.getId());
        Long startedBySchedule = saveJob(null, "game", myGame.getId());

        assertEquals("You cannot see the job with id " + startedByAdmin,
                assertThrows(JobAccessDeniedException.class,
                        () -> service.checkCanSeeJob(instructor, startedByAdmin)).getMessage());
        assertThrows(JobAccessDeniedException.class, () -> service.checkCanSeeJob(instructor, startedBySchedule));
    }

    @Test
    void an_instructor_cannot_see_a_job_that_is_not_about_one_game() {
        Long everyGame = saveJob(me, null, null);
        Long notAGame = saveJob(me, "course", myGame.getId());

        assertThrows(JobAccessDeniedException.class, () -> service.checkCanSeeJob(instructor, everyGame));
        assertThrows(JobAccessDeniedException.class, () -> service.checkCanSeeJob(instructor, notAGame));
    }

    @Test
    void an_instructor_cannot_see_their_job_after_the_game_has_another_owner() {
        Long job = saveJob(me, "game", theirGame.getId());

        assertThrows(GameManagementDeniedException.class, () -> service.checkCanSeeJob(instructor, job));
    }

    @Test
    void a_job_that_does_not_exist_is_not_found() {
        assertEquals("Job with id 12345 not found",
                assertThrows(EntityNotFoundException.class,
                        () -> service.checkCanSeeJob(instructor, 12345L)).getMessage());
    }
}
