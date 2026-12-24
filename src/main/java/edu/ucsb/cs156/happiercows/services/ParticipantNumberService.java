package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.ParticipantNumber;
import edu.ucsb.cs156.happiercows.errors.ResearchDataRefusedException;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ParticipantNumberRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives the players in the research data of a game their participant
 * identifiers (see issue #515 and docs/design/research-data.md).
 *
 * <p>An identifier is the id of the game times 1000, plus a random number from
 * 100 to 999: game 12 and number 345 give 12345. It is unique across games,
 * because the number always has exactly three digits. A player gets their
 * number the first time they are in a file, and keeps it.
 */
@Service
public class ParticipantNumberService {

    static final int FIRST_NUMBER = 100;
    static final int LAST_NUMBER = 999;
    static final int NUMBERS_PER_GAME = LAST_NUMBER - FIRST_NUMBER + 1;

    @Autowired private ParticipantNumberRepository participantNumberRepository;
    @Autowired private GameRepository gameRepository;

    /** Draws the numbers. Tests replace it, to know which numbers come. */
    Random random = new SecureRandom();

    /** The identifier of a participant: the game id, then their three digits */
    public static long identifier(long gameId, int participantNumber) {
        return gameId * 1000 + participantNumber;
    }

    /**
     * The identifiers of these players in a game, by user id. A player who has
     * no number in this game yet gets a random one that nobody in it has had.
     *
     * @param now when the new numbers are given
     * @throws ResearchDataRefusedException if the game has too few numbers left
     */
    @Transactional
    public Map<Long, Long> identifiers(Game game, Collection<Long> userIds, Instant now) {
        // Two downloads at once must not draw the same number
        gameRepository.findForUpdate(game.getId());

        Map<Long, Integer> numbers = new HashMap<>();
        participantNumberRepository.findAllByGameId(game.getId())
                .forEach(given -> numbers.put(given.getUserId(), given.getParticipantNumber()));
        List<Long> withoutNumber = userIds.stream().filter(userId -> !numbers.containsKey(userId)).sorted().toList();

        Set<Integer> used = new HashSet<>(numbers.values());
        List<Integer> free = IntStream.rangeClosed(FIRST_NUMBER, LAST_NUMBER)
                .filter(number -> !used.contains(number))
                .boxed()
                .collect(Collectors.toCollection(ArrayList::new));
        if (withoutNumber.size() > free.size()) {
            throw new ResearchDataRefusedException(
                    ("Game \"%s\" has no participant numbers left for %d more players. Participant numbers have "
                            + "three digits, so a game can have at most %d participants, and %d of them are taken.")
                            .formatted(game.getName(), withoutNumber.size(), NUMBERS_PER_GAME, used.size()));
        }
        for (long userId : withoutNumber) {
            int number = free.remove(random.nextInt(free.size()));
            participantNumberRepository.save(ParticipantNumber.builder()
                    .gameId(game.getId())
                    .userId(userId)
                    .participantNumber(number)
                    .assignedAt(now)
                    .build());
            numbers.put(userId, number);
        }

        Map<Long, Long> identifiers = new HashMap<>();
        userIds.forEach(userId -> identifiers.put(userId, identifier(game.getId(), numbers.get(userId))));
        return identifiers;
    }
}
