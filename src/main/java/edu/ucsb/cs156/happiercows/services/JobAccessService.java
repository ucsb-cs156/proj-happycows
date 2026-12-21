package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.JobAccessDeniedException;
import edu.ucsb.cs156.happiercows.jobs.SingleGameJob;
import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.jobs.entities.Job;
import edu.ucsb.cs156.jobs.repositories.JobsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Which jobs a user may see because they own a game (#497): every job on that
 * one game, whoever started it. Job logs name players, so a user can't see the
 * jobs on a game that now has another owner, even the ones that they started.
 * Nor can they see a job that ran on every game.
 *
 * The rule is the same for an admin, who can also see every job through the
 * endpoints of the lib-jobs library.
 */
@Service
public class JobAccessService {

    @Autowired
    private JobsRepository jobsRepository;

    @Autowired
    private GameAccessService gameAccessService;

    public Page<Job> getJobsUserCanSee(CurrentUser currentUser, Pageable pageable) {
        List<Long> gameIds = getIdsOfGamesUserOwns(currentUser);

        Specification<Job> onGamesUserOwns = (job, query, builder) -> builder.and(
                builder.equal(job.get("scopeType"), SingleGameJob.GAME_SCOPE),
                job.get("scopeId").in(gameIds));

        return jobsRepository.findAll(onGamesUserOwns, pageable);
    }

    public void checkCanSeeJob(CurrentUser currentUser, Long jobId) {
        Job job = jobsRepository.findById(jobId)
                .orElseThrow(() -> new EntityNotFoundException(Job.class, jobId));

        if (!SingleGameJob.GAME_SCOPE.equals(job.getScopeType())
                || !getIdsOfGamesUserOwns(currentUser).contains(job.getScopeId())) {
            throw new JobAccessDeniedException(jobId);
        }
    }

    private List<Long> getIdsOfGamesUserOwns(CurrentUser currentUser) {
        return gameAccessService.getGamesUserOwns(currentUser).stream()
                .map(Game::getId)
                .toList();
    }
}
