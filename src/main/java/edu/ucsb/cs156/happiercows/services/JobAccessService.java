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
 * Which jobs a user may see without being an admin (#439): the ones that they
 * started, on a game that they can still manage. Job logs name players, so a
 * user who started a job on a game that now has another owner can't see it.
 *
 * Admins see every job through the endpoints of the lib-jobs library.
 */
@Service
public class JobAccessService {

    @Autowired
    private JobsRepository jobsRepository;

    @Autowired
    private GameAccessService gameAccessService;

    public Page<Job> getJobsUserCanSee(CurrentUser currentUser, Pageable pageable) {
        Long userId = currentUser.getUser().getId();
        List<Long> gameIds = gameAccessService.getGamesUserCanManage(currentUser).stream()
                .map(Game::getId)
                .toList();

        Specification<Job> startedByUserOnTheirGames = (job, query, builder) -> builder.and(
                builder.equal(job.get("createdById"), userId),
                builder.equal(job.get("scopeType"), SingleGameJob.GAME_SCOPE),
                job.get("scopeId").in(gameIds));

        return jobsRepository.findAll(startedByUserOnTheirGames, pageable);
    }

    public void checkCanSeeJob(CurrentUser currentUser, Long jobId) {
        Job job = jobsRepository.findById(jobId)
                .orElseThrow(() -> new EntityNotFoundException(Job.class, jobId));

        Long userId = currentUser.getUser().getId();
        if (!userId.equals(job.getCreatedById())
                || !SingleGameJob.GAME_SCOPE.equals(job.getScopeType())) {
            throw new JobAccessDeniedException(jobId);
        }
        gameAccessService.checkCanManageGame(currentUser, job.getScopeId());
    }
}
