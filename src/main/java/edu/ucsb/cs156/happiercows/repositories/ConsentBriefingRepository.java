package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

public interface ConsentBriefingRepository extends CrudRepository<ConsentBriefing, Long> {
    List<ConsentBriefing> findByOwnerId(long ownerId);

    /** The briefings attached to a game. The one that was attached last comes first. */
    List<ConsentBriefing> findAllByGameIdOrderByAttachedAtDescIdDesc(long gameId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from consent_briefings b where b.id = :id")
    Optional<ConsentBriefing> findForUpdate(@Param("id") long id);
}
