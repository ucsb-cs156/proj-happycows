package edu.ucsb.cs156.happiercows.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** What a player sends to record a decision. The player is always the current user. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsentDecisionParams {
    private Long gameId;
    /** The briefing that the player read. */
    private Long consentBriefingId;
    /** Yes or no to the use of their data for research. */
    private Boolean agreed;
    /** What the player typed as their electronic signature. */
    private String fullName;
}
