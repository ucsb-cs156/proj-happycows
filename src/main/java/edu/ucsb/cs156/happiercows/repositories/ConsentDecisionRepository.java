package edu.ucsb.cs156.happiercows.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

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
     * The names of the players who have decided about a briefing, whatever they
     * decided. This selects nothing else, so that the decisions stay in the
     * database (see issue #506). It has each player once, also if they changed
     * their mind.
     */
    @Query("select coalesce(u.fullName, u.email) from users u"
            + " where u.id in (select d.userId from consent_decisions d where d.consentBriefingId = :briefingId)"
            + " order by coalesce(u.fullName, u.email), u.id")
    List<String> findNamesOfPlayersWhoDecided(@Param("briefingId") long briefingId);

    /** The names of the players in a game who have not decided about a briefing. */
    @Query("select coalesce(f.user.fullName, f.user.email) from farmer f where f.game.id = :gameId"
            + " and f.user.id not in (select d.userId from consent_decisions d where d.consentBriefingId = :briefingId)"
            + " order by coalesce(f.user.fullName, f.user.email), f.user.id")
    List<String> findNamesOfPlayersWhoHaveNotDecided(
            @Param("gameId") long gameId, @Param("briefingId") long briefingId);

    /**
     * Every player's decisions about one game, newest first. Only for the
     * research data that admins download (see issue #447).
     */
    List<ConsentDecision> findAllByGameIdOrderByIdDesc(long gameId);
}
