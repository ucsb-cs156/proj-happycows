package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.GameConsentBriefing;
import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface GameConsentBriefingRepository extends CrudRepository<GameConsentBriefing, Long> {
    List<GameConsentBriefing> findAllByGameIdAndDetachedAtIsNull(long gameId);
}
