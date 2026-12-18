package edu.ucsb.cs156.happiercows.entities;

import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Data;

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
    private boolean locked;
    private String protocolReference;
    private Long clonedFromId;
}
