package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingRefusedException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.models.GameConsentBriefings;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentDecisionRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Which consent briefings belong to a game, and which one it asks about (see
 * issue #503).
 *
 * <ul>
 * <li>A briefing is attached to no game, or to one.</li>
 * <li>It can be taken off its game until a player has decided about it. After
 * that it stays, even if the game is deleted.</li>
 * <li>A game can have several, one after the other. Only the one that was
 * attached last can be active: the one that players are asked about. A game that
 * has stopped asking has no active briefing.</li>
 * </ul>
 *
 * <p>Call the methods that change something in the transaction that locked the game's row
 * ({@code GameRepository.findForUpdate}). ConsentDecisionService locks it too, so
 * nobody can decide about a briefing while it is being taken off the game.
 */
@Service
public class ConsentBriefingService {
    @Autowired
    private ConsentBriefingRepository consentBriefingRepository;

    @Autowired
    private ConsentDecisionRepository consentDecisionRepository;

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private UserRepository userRepository;

    /** A game's briefings, and who has decided about them, but not what they decided. */
    @Transactional(readOnly = true)
    public GameConsentBriefings describe(Game game) {
        Long activeId = game.getConsentBriefingId();
        return new GameConsentBriefings(
                game.getName(),
                findAttached(game.getId()).stream()
                        .map(briefing -> new GameConsentBriefings.Briefing(
                                briefing.getId(),
                                briefing.getContent().getTitle(),
                                briefing.getAttachedAt(),
                                Objects.equals(briefing.getId(), activeId),
                                briefing.isBetaTestMode(),
                                briefing.getProtocolReference(),
                                !hasDecisions(briefing.getId()),
                                consentDecisionRepository.findNamesOfPlayersWhoDecided(briefing.getId())))
                        .toList(),
                activeId == null
                        ? List.of()
                        : consentDecisionRepository.findNamesOfPlayersWhoHaveNotDecided(game.getId(), activeId));
    }

    /**
     * Makes this the game's active briefing, as chosen on the page for creating
     * or editing the game. It is attached first, if it isn't yet.
     *
     * @param game a game that the user may manage, and that has been saved
     * @param briefingId null to ask about none. The briefing that was active is
     *     then taken off the game, unless a player has decided about it.
     */
    @Transactional
    public void chooseBriefing(Game game, Long briefingId, long userId, boolean admin) {
        Long activeId = game.getConsentBriefingId();
        if (Objects.equals(activeId, briefingId)) {
            return;
        }
        if (briefingId == null) {
            stopAsking(game);
            if (!hasDecisions(activeId)) {
                release(findForUpdate(activeId));
            }
            return;
        }

        ConsentBriefing briefing = findForUpdate(briefingId);
        if (Objects.equals(briefing.getGameId(), game.getId())) {
            askAgainAbout(game, briefing);
        } else {
            attach(game, briefing, userId, admin);
        }
    }

    /**
     * Call this when a game gets a new owner, in the same transaction: its
     * briefings follow, also the earlier ones (see issue #504).
     */
    @Transactional
    public void giveOwnerOfGame(Game game) {
        if (game.getOwnerId() != null) {
            consentBriefingRepository.giveOwnerOfGame(game.getId(), game.getOwnerId());
        }
    }

    /**
     * Gives a briefing another owner. That is possible only while it is not
     * attached to a game, or if its game was deleted: otherwise it has the
     * owner of the game.
     *
     * @throws ConsentBriefingRefusedException if it is attached to a game
     */
    @Transactional
    public void changeOwner(long briefingId, long ownerId) {
        ConsentBriefing briefing = findForUpdate(briefingId);
        if (briefing.getGameId() != null) {
            gameRepository.findById(briefing.getGameId()).ifPresent(game -> {
                throw new ConsentBriefingRefusedException(
                        ("Consent briefing %d is in game \"%s\", so it has the owner of the game."
                                + " Change the owner of the game instead, or of its course if it is in one.")
                                .formatted(briefingId, game.getName()));
            });
        }
        briefing.setOwnerId(ownerId);
        consentBriefingRepository.save(briefing);
    }

    /** Nobody is asked any more, and the briefing stays attached to the game. */
    @Transactional
    public void stopAsking(Game game) {
        game.setConsentBriefingId(null);
    }

    /** Players are asked again about the briefing that was attached to the game last. */
    @Transactional
    public void askAgain(Game game) {
        List<ConsentBriefing> briefings = findAttached(game.getId());
        if (briefings.isEmpty()) {
            throw new ConsentBriefingRefusedException(
                    "Game \"%s\" has no consent briefing.".formatted(game.getName()));
        }
        game.setConsentBriefingId(briefings.get(0).getId());
    }

    /**
     * Takes a briefing off the game. If it was the active one, the one that was
     * attached before it is active again.
     *
     * @throws ConsentBriefingRefusedException if it is not attached to this game,
     *     or if a player has decided about it
     */
    @Transactional
    public void detach(Game game, long briefingId) {
        ConsentBriefing briefing = findForUpdate(briefingId);
        if (!Objects.equals(briefing.getGameId(), game.getId())) {
            throw new ConsentBriefingRefusedException("Consent briefing %d is not attached to game \"%s\"."
                    .formatted(briefingId, game.getName()));
        }
        if (hasDecisions(briefingId)) {
            throw new ConsentBriefingRefusedException(
                    "Consent briefing %d stays with game \"%s\", because a player has already decided about it."
                            .formatted(briefingId, game.getName())
                            + " The game can stop asking players instead.");
        }
        release(briefing);
        if (Objects.equals(game.getConsentBriefingId(), briefingId)) {
            game.setConsentBriefingId(findAttached(game.getId()).stream()
                    .map(ConsentBriefing::getId)
                    .findFirst()
                    .orElse(null));
        }
    }

    /**
     * Call this when a game is deleted. The briefings that nobody decided about
     * can be used in another game. The others stay as they are, as a record of
     * what players were asked.
     */
    @Transactional
    public void releaseUndecided(long gameId) {
        findAttached(gameId).stream()
                .filter(briefing -> !hasDecisions(briefing.getId()))
                .forEach(this::release);
    }

    private void attach(Game game, ConsentBriefing briefing, long userId, boolean admin) {
        if (!admin && briefing.getOwnerId() != userId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (!Objects.equals(game.getOwnerId(), briefing.getOwnerId())) {
            throw new ConsentBriefingRefusedException(game.getOwnerId() == null
                    ? "Game \"%s\" has no owner, so it can't get a consent briefing. Give the game an owner first, on the List Games page."
                            .formatted(game.getName())
                    : ("Consent briefing %d is owned by %s, and game \"%s\" by %s. A briefing must have the same owner as its game."
                            + " Choose a briefing of %s, or duplicate this one as %s.")
                            .formatted(briefing.getId(), ownerName(briefing.getOwnerId()), game.getName(),
                                    ownerName(game.getOwnerId()), ownerName(game.getOwnerId()),
                                    ownerName(game.getOwnerId())));
        }
        if (briefing.getGameId() != null) {
            throw new ConsentBriefingRefusedException(
                    "Consent briefing %d is already attached to %s. A briefing can be in only one game."
                            .formatted(briefing.getId(), describeGame(briefing.getGameId()))
                            + " To use the same text in this game, duplicate the briefing and choose the copy.");
        }
        if (briefing.getContent() == null || !briefing.getContent().isComplete()) {
            throw new ConsentBriefingRefusedException(
                    "Consent briefing %d is not complete, so it cannot be attached to a game."
                            .formatted(briefing.getId()));
        }
        briefing.setGameId(game.getId());
        briefing.setAttachedAt(Instant.now());
        consentBriefingRepository.save(briefing);
        game.setConsentBriefingId(briefing.getId());
    }

    private void askAgainAbout(Game game, ConsentBriefing briefing) {
        long newestId = findAttached(game.getId()).get(0).getId();
        if (briefing.getId() != newestId) {
            throw new ConsentBriefingRefusedException(
                    "Consent briefing %d is an earlier one of this game, and the game can only ask about the newest one."
                            .formatted(briefing.getId())
                            + " To use the earlier text again, duplicate the briefing and choose the copy.");
        }
        game.setConsentBriefingId(briefing.getId());
    }

    private void release(ConsentBriefing briefing) {
        briefing.setGameId(null);
        briefing.setAttachedAt(null);
        consentBriefingRepository.save(briefing);
    }

    private ConsentBriefing findForUpdate(long briefingId) {
        return consentBriefingRepository.findForUpdate(briefingId)
                .orElseThrow(() -> new EntityNotFoundException(ConsentBriefing.class, briefingId));
    }

    private List<ConsentBriefing> findAttached(long gameId) {
        return consentBriefingRepository.findAllByGameIdOrderByAttachedAtDescIdDesc(gameId);
    }

    private boolean hasDecisions(long briefingId) {
        return consentDecisionRepository.existsByConsentBriefingId(briefingId);
    }

    /** The full name of a user, or their email if they have none */
    private String ownerName(long userId) {
        return userRepository.findById(userId)
                .map(user -> user.getFullName() != null ? user.getFullName() : user.getEmail())
                .orElse("the user with id %d".formatted(userId));
    }

    private String describeGame(long gameId) {
        return gameRepository.findById(gameId)
                .map(game -> "game \"%s\"".formatted(game.getName()))
                .orElse("a game that was deleted");
    }
}
