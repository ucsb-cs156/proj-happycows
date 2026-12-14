package edu.ucsb.cs156.happiercows.services;

import java.util.function.Consumer;

import edu.ucsb.cs156.happiercows.entities.Farmer;

/**
 * Makes a change to one farm take turns with everything else that changes the
 * same farm.
 *
 * <p>A job lists the farmers of a game, then changes and saves them one at a
 * time. By the time it reaches a farmer, the copy it listed may be out of
 * date: the farmer may have bought or sold cows since. Saving that copy would
 * undo their purchase or sale (issue #401). A job therefore makes each
 * farmer's change through this interface.
 */
@FunctionalInterface
public interface FarmLock {

  /**
   * Runs change on the given farmer's current values, in one transaction of
   * its own, with the farmer's row locked. Until change has finished, a
   * purchase or sale by that farmer, and any other call of this method for
   * them, waits. Other farmers are not affected.
   *
   * <p>Everything change reads or writes through a repository is part of the
   * same transaction, so the farmer and their herds are saved together or not
   * at all.
   *
   * @param farmer says which farmer; this copy is not changed or saved
   * @param change is given the farmer as now stored, and should save it. It is
   *     not run if the farmer no longer exists.
   */
  void withLockedFarmer(Farmer farmer, Consumer<Farmer> change);
}
