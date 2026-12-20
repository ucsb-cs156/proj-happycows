package edu.ucsb.cs156.happiercows.jobs;

import edu.ucsb.cs156.jobs.services.JobContextConsumer;

/**
 * A job that works on one game. The game is stored with the job, as its scope,
 * so that {@link edu.ucsb.cs156.happiercows.services.JobAccessService} can tell
 * whether an instructor may see it.
 */
public interface SingleGameJob extends JobContextConsumer {

    String GAME_SCOPE = "game";

    /** The id of the game that this job works on. */
    @Override
    Long getScopeId();

    @Override
    default String getScopeType() {
        return GAME_SCOPE;
    }
}
