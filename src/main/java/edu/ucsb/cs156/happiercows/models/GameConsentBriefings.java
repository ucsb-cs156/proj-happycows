package edu.ucsb.cs156.happiercows.models;

import java.time.Instant;
import java.util.List;

/**
 * The consent briefings of a game, for the people who manage it: which players
 * have decided about each, but not what they decided (see issue #506).
 *
 * <p>Instructors must never learn that, so do not add anything here that
 * depends on it. That includes when a player decided, and how often: it would
 * show that somebody changed their mind.
 *
 * @param briefings the one that was attached last comes first
 * @param notDecided the names of the players in the game who have not decided
 *     about the active briefing. It is empty if none is active.
 */
public record GameConsentBriefings(String gameName, List<Briefing> briefings, List<String> notDecided) {

    /**
     * @param active whether players are asked about this one now
     * @param detachable whether no player has decided about it yet
     * @param decided the names of the players who have decided about it
     */
    public record Briefing(
            long id,
            String title,
            Instant attachedAt,
            boolean active,
            boolean betaTestMode,
            String protocolReference,
            boolean detachable,
            List<String> decided) {}
}
