package edu.ucsb.cs156.happiercows.entities;

import com.fasterxml.jackson.annotation.JsonProperty;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Data;

/**
 * What players read before they decide whether their data may be used for
 * research.
 *
 * <p>A briefing is attached to no game, or to one (#503). A game can have
 * several, one after the other. The active one, which players are asked about,
 * is in {@link Game}, and is always the one that was attached last. The rules
 * are in ConsentBriefingService.
 */
@Data
@Entity(name = "consent_briefings")
public class ConsentBriefing {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    @Column(nullable = false)
    private long ownerId;
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
    @Embedded
    private ConsentBriefingContent content = new ConsentBriefingContent();
    private boolean betaTestMode = true;
    private String protocolReference;
    private Long clonedFromId;

    /**
     * The game that this briefing is attached to, or null. The game may have
     * been deleted: a briefing that players decided about stays attached.
     */
    private Long gameId;
    private Instant attachedAt;

    /** An attached briefing cannot be edited or deleted, because players may have read it. */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public boolean isLocked() {
        return gameId != null;
    }
}
