package edu.ucsb.cs156.happiercows.errors;

/**
 * Thrown when a consent briefing cannot be attached to a game, taken off it, or
 * asked about (see issue #503). The message says why, and what to do instead.
 */
public class ConsentBriefingRefusedException extends RuntimeException {
    public ConsentBriefingRefusedException(String message) {
        super(message);
    }
}
