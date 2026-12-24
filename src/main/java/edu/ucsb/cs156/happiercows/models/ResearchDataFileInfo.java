package edu.ucsb.cs156.happiercows.models;

import java.time.Instant;

/**
 * A file of research data that was made for a game, for the admins' list (see
 * issue #447).
 *
 * @param madeBy the full name of the admin who made it
 * @param playersWhoChangedToNo how many players in the file have changed their
 *     decision to no since it was made. If this is more than 0, the
 *     researchers who have the file need a new one.
 */
public record ResearchDataFileInfo(
        long id,
        Instant madeAt,
        String madeBy,
        String madeFor,
        boolean testData,
        boolean namesList,
        int playersWhoChangedToNo) {
}
