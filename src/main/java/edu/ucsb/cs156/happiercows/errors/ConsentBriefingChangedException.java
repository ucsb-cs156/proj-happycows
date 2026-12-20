package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when a player decides about a briefing that is no longer attached to
 * the game, for example because it was replaced while they were reading it.
 * Nobody may agree to a text that they did not see (see issue #443).
 */
public class ConsentBriefingChangedException extends RuntimeException {
    /**
     * @param gameName the name of the game
     * @param removed true if the game has no briefing now, false if it has another one
     */
    public ConsentBriefingChangedException(String gameName, boolean removed) {
        super(removed
                ? "The consent briefing for game \"%s\" was removed while you were reading it.".formatted(gameName)
                        + " The game does not ask for a decision any more."
                : "The consent briefing for game \"%s\" was replaced while you were reading it.".formatted(gameName)
                        + " Please read the new one, and decide again.");
    }
}
