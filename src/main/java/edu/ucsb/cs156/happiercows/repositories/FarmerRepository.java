package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.FarmerKey;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

@Repository
public interface FarmerRepository extends CrudRepository<Farmer, FarmerKey> {
    @Query("SELECT uc FROM farmer uc WHERE uc.game.id = :gameId AND uc.user.id = :userId")
    Optional<Farmer> findByGameIdAndUserId(Long gameId, Long userId);

    // Reads the farmer and locks their row until the current transaction ends.
    // Any other transaction that calls this for the same farmer waits, and then
    // reads the values this transaction wrote. Use it, inside a transaction, to
    // read a farmer whose money, cows or herds are about to be changed, so that
    // two changes to one farm take turns instead of overwriting each other.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT uc FROM farmer uc WHERE uc.game.id = :gameId AND uc.user.id = :userId")
    Optional<Farmer> findByGameIdAndUserIdForUpdate(Long gameId, Long userId);

    @Query("SELECT uc FROM farmer uc WHERE uc.game.id = :gameId")
    Iterable<Farmer> findByGameId(Long gameId);

    @Query("SELECT uc FROM farmer uc WHERE uc.game.id = :gameId AND uc.user.id IN :userIds")
    Iterable<Farmer> findByGameIdAndUserIdIn(Long gameId, Collection<Long> userIds);
}
