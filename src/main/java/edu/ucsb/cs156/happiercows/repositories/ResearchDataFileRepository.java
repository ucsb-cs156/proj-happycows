package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.ResearchDataFile;
import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * The record of research data files (see issue #447). Like the decisions, the
 * records are only ever added.
 */
public interface ResearchDataFileRepository extends Repository<ResearchDataFile, Long> {
    ResearchDataFile save(ResearchDataFile file);

    /** The files made for one game, newest first. */
    List<ResearchDataFile> findAllByGameIdOrderByIdDesc(long gameId);
}
