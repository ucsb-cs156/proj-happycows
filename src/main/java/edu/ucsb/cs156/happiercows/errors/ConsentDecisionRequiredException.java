package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when a player joins a game with a consent briefing without having
 * decided about it (see issue #443). Either decision lets them join.
 */
public class ConsentDecisionRequiredException extends RuntimeException {
    public ConsentDecisionRequiredException(String gameName) {
        super(("Game \"%s\" asks whether your data may be used for research."
                + " Read its consent briefing and decide, yes or no, before you join.").formatted(gameName));
    }
}
