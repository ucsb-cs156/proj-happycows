package edu.ucsb.cs156.happiercows.services;

import java.util.function.Consumer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;

/**
 * Locks a farmer with the same row lock that buying and selling take (see
 * {@link FarmerRepository#findByGameIdAndUserIdForUpdate}), so that jobs and
 * requests that change one farm take turns.
 */
@Service
public class FarmLockService implements FarmLock {

  @Autowired private FarmerRepository farmerRepository;

  @Override
  @Transactional
  public void withLockedFarmer(Farmer farmer, Consumer<Farmer> change) {
    farmerRepository
        .findByGameIdAndUserIdForUpdate(farmer.getGameId(), farmer.getUserId())
        .ifPresent(change);
  }
}
