package edu.ucsb.cs156.happiercows.models;

import java.time.Instant;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;

/**
 * One of the current user's own decisions, with the full text of the briefing
 * that they read. Only ever sent to the player who made it (see issue #443).
 *
 * @param gameName the name of the game, or null if it has been deleted
 */
public record MyConsentDecision(
        long id,
        long gameId,
        String gameName,
        ConsentBriefing consentBriefing,
        boolean agreed,
        String fullName,
        Instant decidedAt) {
}
