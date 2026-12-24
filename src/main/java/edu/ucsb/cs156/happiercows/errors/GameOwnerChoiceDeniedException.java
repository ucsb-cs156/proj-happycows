package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when somebody who is not an admin creates a game for somebody else
 * (#499). An instructor's new game always belongs to that instructor.
 */
public class GameOwnerChoiceDeniedException extends RuntimeException {
    public GameOwnerChoiceDeniedException() {
        super("Only an admin can create a game for somebody else. Leave out the owner, and the game will be yours.");
    }
}
