package edu.ucsb.cs156.happiercows.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * A record that an admin made a file of research data for a game, or a list
 * of the names and participant numbers in it, and who it is for (see issues
 * #447 and #515). When a player in it later changes their decision to no, the
 * admin sends those people a new file, and they delete this one.
 *
 * <p>Who was in the file follows from the dates of the consent decisions,
 * which are never changed or deleted.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Immutable
@Entity(name = "research_data_files")
public class ResearchDataFile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    /** Not a foreign key: the record stays when the game is deleted. */
    private long gameId;

    private long madeByUserId;

    /** Who the admin made the file for, such as a research team. */
    @Column(nullable = false)
    private String madeFor;

    @Column(nullable = false)
    private Instant madeAt;

    /** Whether a player in the file agreed to a briefing in beta test mode. */
    private boolean testData;

    /** Whether it was the list of names and participant numbers (#515). */
    private boolean namesList;
}
