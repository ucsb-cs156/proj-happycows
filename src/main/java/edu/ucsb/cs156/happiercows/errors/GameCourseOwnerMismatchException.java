package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when a game would be linked to a course that has a different owner.
 * A game in a course must have the same owner as the course (#438). See
 * {@link edu.ucsb.cs156.happiercows.services.CourseAccessService#checkCanLinkGameToCourse}.
 */
public class GameCourseOwnerMismatchException extends RuntimeException {
    /**
     * @param game a description of the game, such as its name in quotes
     * @param gameOwner the name of the game's owner, or null if it has none
     * @param course a description of the course
     * @param courseOwner the name of the course's owner, or null if it has none
     */
    public GameCourseOwnerMismatchException(String game, String gameOwner, String course, String courseOwner) {
        super(("Game %s %s, but course %s %s. A game and its course must have the same owner."
                + " To link them, first change the owner of the game on the List Games page,"
                + " or of the course on the Courses page."
                + " Changing the owner of a course also changes the owner of every game in it.")
                .formatted(game, ownedBy(gameOwner), course, ownedBy(courseOwner)));
    }

    private static String ownedBy(String owner) {
        return owner == null ? "has no owner" : "is owned by " + owner;
    }
}
