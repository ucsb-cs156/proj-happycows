package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/** Management access is independent of permission to join or play a game. */
@Service
public class GameAccessService {
    @Autowired
    private GameRepository gameRepository;

    /** Admins manage every game; instructors manage only games with their owner id. */
    public boolean canManageGame(CurrentUser currentUser, Game game) {
        if (hasRole(currentUser, "ROLE_ADMIN")) {
            return true;
        }
        return hasRole(currentUser, "ROLE_INSTRUCTOR") && isOwner(currentUser, game);
    }

    private static boolean isOwner(CurrentUser currentUser, Game game) {
        return Objects.equals(game.getOwnerId(), currentUser.getUser().getId());
    }

    public Game findGameToManage(CurrentUser currentUser, Long gameId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new EntityNotFoundException(Game.class, gameId));
        if (!canManageGame(currentUser, game)) {
            throw new GameManagementDeniedException(gameId);
        }
        return game;
    }

    /**
     * Admins pass without a lookup, preserving legacy operations such as upserting
     * a game and removing farmers whose game no longer exists.
     */
    public void checkCanManageGame(CurrentUser currentUser, Long gameId) {
        if (hasRole(currentUser, "ROLE_ADMIN")) {
            return;
        }
        if (gameId == null) {
            throw new GameManagementDeniedException(null);
        }
        findGameToManage(currentUser, gameId);
    }

    public List<Game> getGamesUserCanManage(CurrentUser currentUser) {
        return getGames(game -> canManageGame(currentUser, game));
    }

    /**
     * The games with this user's owner id. Unlike {@link #getGamesUserCanManage},
     * for an admin this is not every game (#496).
     */
    public List<Game> getGamesUserOwns(CurrentUser currentUser) {
        return getGames(game -> isOwner(currentUser, game));
    }

    private List<Game> getGames(Predicate<Game> condition) {
        return StreamSupport.stream(gameRepository.findAll().spliterator(), false)
                .filter(condition)
                .collect(Collectors.toList());
    }

    private static boolean hasRole(CurrentUser currentUser, String role) {
        return currentUser.getRoles().stream()
                .anyMatch(authority -> role.equals(authority.getAuthority()));
    }
}
