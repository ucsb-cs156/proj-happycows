package edu.ucsb.cs156.happiercows.repositories;

import java.util.List;

import org.springframework.data.repository.Repository;

import edu.ucsb.cs156.happiercows.entities.ConsentDecision;

/**
 * Consent decisions (see issue #443). This is not a CrudRepository on purpose:
 * decisions are only ever added, never changed or deleted. Most queries are for
 * one player's own decisions; see {@link ConsentDecision} before adding one that
 * is not.
 */
public interface ConsentDecisionRepository extends Repository<ConsentDecision, Long> {
    ConsentDecision save(ConsentDecision decision);

    /** One player's decisions, newest first. */
    List<ConsentDecision> findAllByUserIdOrderByIdDesc(long userId);

    boolean existsByUserIdAndGameIdAndConsentBriefingId(long userId, long gameId, long consentBriefingId);

    /** Whether any player has decided about this briefing, without saying who or what. */
    boolean existsByConsentBriefingId(long consentBriefingId);

    /**
     * Every player's decisions about one game, newest first. Only for the
     * research data that admins download (see issue #447).
     */
    List<ConsentDecision> findAllByGameIdOrderByIdDesc(long gameId);
}
