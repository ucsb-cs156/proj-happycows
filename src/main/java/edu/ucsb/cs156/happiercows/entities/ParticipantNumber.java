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
 * The participant number of a player in the research data of a game (see
 * issue #515). It is drawn at random once, from 100 to 999, and kept, so that
 * every file of research data for the game, and the list of names, have the
 * same numbers. A number is never reused in a game, also when its player
 * changes their decision to no. The files show it as part of an identifier
 * that also has the game (see ParticipantNumberService).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Immutable
@Entity(name = "participant_numbers")
public class ParticipantNumber {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    /** Not a foreign key: the numbers stay when the game is deleted. */
    private long gameId;

    private long userId;

    /** From 100 to 999 */
    private int participantNumber;

    @Column(nullable = false)
    private Instant assignedAt;
}
