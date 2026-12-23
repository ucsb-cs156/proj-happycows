package edu.ucsb.cs156.happiercows.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import edu.ucsb.cs156.happiercows.entities.Game;


@Repository
public interface GameRepository extends CrudRepository<Game, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from game g where g.id = :id")
    Optional<Game> findForUpdate(@Param("id") Long id);

    @Query("SELECT sum(uc.numOfCows) from farmer uc where uc.game.id = :gameId")
    Optional<Integer> getNumCows(Long gameId);

    @Query("SELECT COUNT(*) FROM farmer uc WHERE uc.game.id = :gameId")
    Optional<Integer> getNumUsers(Long gameId);

    List<Game> findAllByCourseId(Long courseId);

    /** The games in a course, locked until the transaction ends, like {@link #findForUpdate}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from game g where g.courseId = :courseId order by g.id")
    List<Game> findAllByCourseIdForUpdate(@Param("courseId") Long courseId);
}
