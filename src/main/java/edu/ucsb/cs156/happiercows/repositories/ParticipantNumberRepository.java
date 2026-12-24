package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.ParticipantNumber;
import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * The participant numbers of the research data (see issue #515). They are only
 * ever added, so that a player keeps their number, and a number is never used
 * for somebody else.
 */
public interface ParticipantNumberRepository extends Repository<ParticipantNumber, Long> {
    ParticipantNumber save(ParticipantNumber participantNumber);

    /** The numbers given in one game */
    List<ParticipantNumber> findAllByGameId(long gameId);
}
