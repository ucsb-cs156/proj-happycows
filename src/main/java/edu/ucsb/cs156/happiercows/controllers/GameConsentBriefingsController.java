package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.models.GameConsentBriefings;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingService;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The consent briefings of a game, for the people who manage it (see issues
 * #503 and #506). A briefing is attached on the page for creating or editing the game,
 * so that is in {@link GameController}.
 */
@Tag(name = "Consent briefings of a game")
@RequestMapping("/api/game/consent-briefings")
@PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
@RestController
public class GameConsentBriefingsController extends ApiController {
    @Autowired
    ConsentBriefingService consentBriefingService;

    @Autowired
    GameAccessService gameAccessService;

    @Autowired
    GameRepository gameRepository;

    @Operation(summary = "The consent briefings of a game, and who has decided about them, but not what they decided")
    @GetMapping("")
    public GameConsentBriefings list(@Parameter(name = "gameId") @RequestParam long gameId) {
        return consentBriefingService.describe(gameAccessService.findGameToManage(getCurrentUser(), gameId));
    }

    @Operation(summary = "Take a consent briefing off a game. This is refused once a player has decided about it")
    @DeleteMapping("")
    @Transactional
    public Object detach(
            @Parameter(name = "gameId") @RequestParam long gameId,
            @Parameter(name = "briefingId") @RequestParam long briefingId) {
        consentBriefingService.detach(lockGameToManage(gameId), briefingId);
        return genericMessage(
                "Consent briefing with id %d detached from game with id %d".formatted(briefingId, gameId));
    }

    @Operation(summary = "Stop asking the players of a game for a decision. Its consent briefings stay attached")
    @PutMapping("/stop")
    @Transactional
    public Object stopAsking(@Parameter(name = "gameId") @RequestParam long gameId) {
        consentBriefingService.stopAsking(lockGameToManage(gameId));
        return genericMessage("Game with id %d has stopped asking".formatted(gameId));
    }

    @Operation(summary = "Ask the players of a game again, about its newest consent briefing")
    @PutMapping("/ask")
    @Transactional
    public Object askAgain(@Parameter(name = "gameId") @RequestParam long gameId) {
        consentBriefingService.askAgain(lockGameToManage(gameId));
        return genericMessage("Game with id %d is asking again".formatted(gameId));
    }

    // The game is locked before it is read, so that the change is made to its
    // newest version.
    private Game lockGameToManage(long gameId) {
        Game game = gameRepository.findForUpdate(gameId)
                .orElseThrow(() -> new EntityNotFoundException(Game.class, gameId));
        if (!gameAccessService.canManageGame(getCurrentUser(), game)) {
            throw new GameManagementDeniedException(gameId);
        }
        return game;
    }
}
