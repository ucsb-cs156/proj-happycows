package edu.ucsb.cs156.happiercows.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.NotEnrolledInCourseAssociatedWithGameException;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;

/**
 * Finds the farmer that a request is about. Several endpoints come in pairs,
 * one for the logged-in user's own farm and one for an admin to see any farm.
 * Both halves of each pair use this service, so that every "own farm" endpoint
 * applies the same rule about who may see it. See issue #282.
 *
 * <p>This service does not check roles. The admin endpoints still need
 * <code>@PreAuthorize</code>.
 */
@Service
public class FarmerLookupService {

  @Autowired private FarmerRepository farmerRepository;

  @Autowired private GameRepository gameRepository;

  @Autowired private CourseAccessService courseAccessService;

  /**
   * The game, if this user may play it: when the game is linked to a course,
   * the user must be on the roster of that course (or be an admin).
   */
  public Game getGameForUser(User user, Long gameId) {
    Game game =
        gameRepository
            .findById(gameId)
            .orElseThrow(() -> new EntityNotFoundException("Game", gameId));
    if (game.getCourseId() != null && !courseAccessService.isEligibleForGame(user, game)) {
      throw new NotEnrolledInCourseAssociatedWithGameException();
    }
    return game;
  }

  /** The user's own farmer, if the user may still play the game. */
  public Farmer getOwnFarmer(User user, Long gameId) {
    getGameForUser(user, gameId);
    return getAnyFarmer(gameId, user.getId());
  }

  /** Any user's farmer. Only for endpoints that are limited to admins. */
  public Farmer getAnyFarmer(Long gameId, Long userId) {
    return farmerRepository
        .findByGameIdAndUserId(gameId, userId)
        .orElseThrow(
            () -> new EntityNotFoundException(Farmer.class, "gameId", gameId, "userId", userId));
  }
}
