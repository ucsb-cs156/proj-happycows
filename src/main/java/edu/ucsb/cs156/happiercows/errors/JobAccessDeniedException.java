package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when the current user may not see a job or its log. See
 * {@link edu.ucsb.cs156.happiercows.services.JobAccessService}.
 */
public class JobAccessDeniedException extends RuntimeException {
    public JobAccessDeniedException(Long jobId) {
        super("You cannot see the job with id %s".formatted(jobId));
    }
}
