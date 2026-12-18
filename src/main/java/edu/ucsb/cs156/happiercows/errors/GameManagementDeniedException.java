package edu.ucsb.cs156.happiercows.errors;

/** Thrown when the current user may not manage a game. */
public class GameManagementDeniedException extends RuntimeException {
    public GameManagementDeniedException(Long gameId) {
        super("You cannot manage the game with id %s".formatted(gameId));
    }
}
