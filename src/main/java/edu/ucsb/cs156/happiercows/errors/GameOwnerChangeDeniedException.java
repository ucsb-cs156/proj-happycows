package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when a game in a course would get a different owner than the course.
 * A game in a course must have the same owner as the course (#479). See
 * {@link edu.ucsb.cs156.happiercows.services.CourseAccessService#checkCanChangeGameOwner}.
 */
public class GameOwnerChangeDeniedException extends RuntimeException {
    /**
     * @param game a description of the game, such as its name in quotes
     * @param course a description of the course that the game is in
     * @param courseOwner the name of the course's owner, or null if it has none
     */
    public GameOwnerChangeDeniedException(String game, String course, String courseOwner) {
        super(("Game %s is in course %s, which %s. A game and its course must have the same owner."
                + " To change the owner of both, change the owner of the course on the Courses page."
                + " To change only the owner of this game, first edit the game and set its course to No Course.")
                .formatted(game, course, courseOwner == null ? "has no owner" : "is owned by " + courseOwner));
    }
}
