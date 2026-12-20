package edu.ucsb.cs156.happiercows.entities;

import java.time.Instant;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A player's decision about the use of their data in a game for research, and
 * the briefing that they read before deciding (see issue #443).
 *
 * <p>Decisions are never changed or deleted. A player who changes their mind
 * adds a new one, and the newest one for a game counts. The older ones show
 * what the player agreed to, and when.
 *
 * <p>Decisions are private. The briefing promises that the instructor and the
 * course staff never see them. So do not refer to this class from
 * {@link User}, {@link Farmer} or {@link Game}, which are sent to the browser
 * in many places, and do not put decisions in logs, reports or statistics.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Immutable
@Entity(name = "consent_decisions")
public class ConsentDecision {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    private long userId;

    /** Not a foreign key: the decision stays when the game is deleted. */
    private long gameId;

    private long consentBriefingId;

    private boolean agreed;

    /** What the player typed as their electronic signature. */
    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private Instant decidedAt;
}
