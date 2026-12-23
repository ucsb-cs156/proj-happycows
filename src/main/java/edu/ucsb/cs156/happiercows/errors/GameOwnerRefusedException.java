package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when an admin creates a game for somebody who can't own one (#499).
 * Only instructors and admins can own a game, as in
 * {@link edu.ucsb.cs156.happiercows.controllers.OwnersController}.
 */
public class GameOwnerRefusedException extends RuntimeException {
    /**
     * @param owner the name of the user who was chosen as the owner
     */
    public GameOwnerRefusedException(String owner) {
        super(("%s can't own a game, because they are not an instructor or an admin."
                + " Choose another owner, or first make them an instructor on the Users page.")
                .formatted(owner));
    }
}
