package edu.ucsb.cs156.happiercows.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Data;

@Data
@Entity(name = "game_consent_briefings")
@Table(name = "game_consent_briefings")
public class GameConsentBriefing {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    private long gameId;
    private long consentBriefingId;
    private Instant attachedAt;
    private Instant detachedAt;
}
