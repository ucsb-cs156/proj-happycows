package edu.ucsb.cs156.happiercows.services;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingChangedException;
import edu.ucsb.cs156.happiercows.errors.ConsentDecisionRefusedException;
import edu.ucsb.cs156.happiercows.errors.CourseAccessDeniedException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.GameHiddenException;
import edu.ucsb.cs156.happiercows.models.ConsentDecisionParams;
import edu.ucsb.cs156.happiercows.models.MyConsentDecision;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentDecisionRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;

/**
 * Each player's decisions about the use of their data for research (see issue
 * #443). Every method is about one player's own decisions: nobody else, not
 * even the instructor of the game, may see them.
 */
@Service
public class ConsentDecisionService {
    static final int MAX_NAME_LENGTH = 255;

    @Autowired
    private ConsentDecisionRepository consentDecisionRepository;

    @Autowired
    private ConsentBriefingRepository consentBriefingRepository;

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private CourseAccessService courseAccessService;

    /**
     * Records a decision of this player, as a new row.
     *
     * <p>A player may decide about the briefing that is attached now to a game
     * that they may join. They may also say no, at any time, to a briefing that
     * they decided about before, even if the game has ended, is hidden, has
     * another briefing or has been deleted, or if they were removed from it.
     *
     * @throws ConsentDecisionRefusedException if something is missing, such as the signature
     * @throws ConsentBriefingChangedException if the briefing is not the game's briefing now
     * @throws EntityNotFoundException if there is no such game
     * @throws GameHiddenException if the game is hidden
     * @throws CourseAccessDeniedException if the player may not join the game
     */
    @Transactional
    public MyConsentDecision record(User player, ConsentDecisionParams params) {
        if (params.getGameId() == null || params.getConsentBriefingId() == null || params.getAgreed() == null) {
            throw new ConsentDecisionRefusedException("Choose yes or no.");
        }
        String fullName = params.getFullName() == null ? "" : params.getFullName().strip();
        if (fullName.isEmpty()) {
            throw new ConsentDecisionRefusedException("Type your full name to sign your decision.");
        }
        if (fullName.length() > MAX_NAME_LENGTH) {
            throw new ConsentDecisionRefusedException(
                    "Your full name can have at most %d characters.".formatted(MAX_NAME_LENGTH));
        }

        long gameId = params.getGameId();
        long briefingId = params.getConsentBriefingId();
        boolean sayingNoAgain = !params.getAgreed()
                && consentDecisionRepository.existsByUserIdAndGameIdAndConsentBriefingId(
                        player.getId(), gameId, briefingId);
        if (!sayingNoAgain) {
            checkGameAsksAbout(player, gameId, briefingId);
        }

        ConsentDecision decision = consentDecisionRepository.save(ConsentDecision.builder()
                .userId(player.getId())
                .gameId(gameId)
                .consentBriefingId(briefingId)
                .agreed(params.getAgreed())
                .fullName(fullName)
                .decidedAt(Instant.now())
                .build());
        return view(decision,
                gameRepository.findById(gameId).map(Game::getName).orElse(null),
                consentBriefingRepository.findById(briefingId).orElse(null));
    }

    /**
     * Refuses the decision unless this player may join the game, and this is
     * its briefing now. The game stays locked until the decision is saved, so
     * that its briefing cannot be replaced in between.
     */
    private void checkGameAsksAbout(User player, long gameId, long briefingId) {
        Game game = gameRepository.findForUpdate(gameId)
                .orElseThrow(() -> new EntityNotFoundException("Game", gameId));
        if (game.isHidden()) {
            throw new GameHiddenException(gameId);
        }
        if (!courseAccessService.isEligibleForGame(player, game)) {
            throw new CourseAccessDeniedException(gameId);
        }
        if (!Objects.equals(game.getConsentBriefingId(), briefingId)) {
            throw new ConsentBriefingChangedException(game.getName(), game.getConsentBriefingId() == null);
        }
    }

    /**
     * Whether this player may join this game as far as consent goes: the game
     * has no briefing, or the player has decided, yes or no, about the one that
     * it has now.
     */
    public boolean hasDecided(User player, Game game) {
        return game.getConsentBriefingId() == null
                || consentDecisionRepository.existsByUserIdAndGameIdAndConsentBriefingId(
                        player.getId(), game.getId(), game.getConsentBriefingId());
    }

    /**
     * A briefing that this player may read: one that they decided about in this
     * game, or the one that the game asks them about now.
     *
     * @throws ConsentBriefingChangedException if it is neither
     * @throws EntityNotFoundException if there is no such game
     * @throws GameHiddenException if the game is hidden
     * @throws CourseAccessDeniedException if the player may not join the game
     */
    @Transactional
    public ConsentBriefing findBriefing(User player, long gameId, long briefingId) {
        if (!consentDecisionRepository.existsByUserIdAndGameIdAndConsentBriefingId(player.getId(), gameId, briefingId)) {
            checkGameAsksAbout(player, gameId, briefingId);
        }
        return consentBriefingRepository.findById(briefingId)
                .orElseThrow(() -> new EntityNotFoundException(ConsentBriefing.class, briefingId));
    }

    /** This player's own decisions, newest first, each with its briefing. */
    public List<MyConsentDecision> findMine(User player) {
        List<ConsentDecision> decisions = consentDecisionRepository.findAllByUserIdOrderByIdDesc(player.getId());
        Map<Long, String> gameNames = StreamSupport.stream(
                gameRepository.findAllById(decisions.stream().map(ConsentDecision::getGameId).toList()).spliterator(),
                false)
                .collect(Collectors.toMap(Game::getId, Game::getName));
        Map<Long, ConsentBriefing> briefings = StreamSupport.stream(
                consentBriefingRepository.findAllById(
                        decisions.stream().map(ConsentDecision::getConsentBriefingId).toList()).spliterator(),
                false)
                .collect(Collectors.toMap(ConsentBriefing::getId, Function.identity()));
        return decisions.stream()
                .map(decision -> view(decision,
                        gameNames.get(decision.getGameId()),
                        briefings.get(decision.getConsentBriefingId())))
                .toList();
    }

    private static MyConsentDecision view(ConsentDecision decision, String gameName, ConsentBriefing briefing) {
        return new MyConsentDecision(
                decision.getId(),
                decision.getGameId(),
                gameName,
                briefing,
                decision.isAgreed(),
                decision.getFullName(),
                decision.getDecidedAt());
    }
}
