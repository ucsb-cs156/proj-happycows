package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.GameConsentBriefing;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

public interface GameConsentBriefingRepository extends CrudRepository<GameConsentBriefing, Long> {
    Optional<GameConsentBriefing> findByGameIdAndDetachedAtIsNull(long gameId);
}
