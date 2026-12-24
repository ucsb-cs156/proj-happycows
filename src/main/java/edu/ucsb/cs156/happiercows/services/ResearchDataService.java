package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.FarmerActivity;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.entities.ResearchDataFile;
import edu.ucsb.cs156.happiercows.entities.Student;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.ResearchDataRefusedException;
import edu.ucsb.cs156.happiercows.helpers.ResearchDataFiles;
import edu.ucsb.cs156.happiercows.helpers.ResearchDataFiles.NamedParticipant;
import edu.ucsb.cs156.happiercows.helpers.ResearchDataFiles.Participant;
import edu.ucsb.cs156.happiercows.models.ResearchDataFileInfo;
import edu.ucsb.cs156.happiercows.repositories.ChatMessageRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentDecisionRepository;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerActivityRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.GameStatsRepository;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;
import edu.ucsb.cs156.happiercows.repositories.ResearchDataFileRepository;
import edu.ucsb.cs156.happiercows.repositories.StudentRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.utilities.CanonicalFormConverter;
import edu.ucsb.cs156.happiercows.utilities.PacificTimeUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes the files of research data that admins give to researchers, and the
 * list of the names and participant numbers in them, and keeps a record of
 * them (see issues #447 and #515, and docs/design/research-data.md).
 *
 * <p>Only players whose newest decision about the game is yes are in a file,
 * and if the game is linked to a course, only students on its roster. Each has
 * a participant identifier, which stays the same in every file of the game
 * (see ParticipantNumberService).
 */
@Service
public class ResearchDataService {

    static final int MAX_MADE_FOR_LENGTH = 255;

    @Autowired private GameRepository gameRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private ConsentDecisionRepository consentDecisionRepository;
    @Autowired private ConsentBriefingRepository consentBriefingRepository;
    @Autowired private ProfitRepository profitRepository;
    @Autowired private FarmerActivityRepository farmerActivityRepository;
    @Autowired private GameStatsRepository gameStatsRepository;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private ResearchDataFileRepository researchDataFileRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ParticipantNumberService participantNumberService;

    /** A file, and the name to save it under */
    public record Download(String fileName, byte[] content) {}

    /**
     * The players in a file, in the order of their identifiers, with the
     * decisions that count and the briefings that they agreed to
     */
    private record Agreed(
            List<Farmer> players,
            Map<Long, Long> identifiers,
            Map<Long, ConsentDecision> decisions,
            Map<Long, ConsentBriefing> briefings) {

        ConsentBriefing briefingOf(Farmer farmer) {
            return briefings.get(decisions.get(farmer.getUser().getId()).getConsentBriefingId());
        }

        long identifierOf(Farmer farmer) {
            return identifiers.get(farmer.getUser().getId());
        }

        boolean isTestData() {
            return players.stream().anyMatch(farmer -> briefingOf(farmer).isBetaTestMode());
        }
    }

    /**
     * Makes a file of research data for a game, and records who made it, and
     * who it is for.
     *
     * @param admin the admin who makes it
     * @param madeFor who the file is for, such as a research team
     * @param gradesFinal whether the admin confirmed that grades are final.
     *     Before then, the file could tell the instructor who agreed.
     * @param now the time to make it at
     * @throws EntityNotFoundException if there is no such game
     * @throws ResearchDataRefusedException if the file may not be made yet,
     *     or nobody agreed
     */
    @Transactional
    public Download makeFile(User admin, long gameId, String madeFor, boolean gradesFinal, Instant now)
            throws IOException {
        Game game = findGame(gameId);
        String recipient = checkCanMake(game, madeFor, gradesFinal, now);
        Agreed agreed = agreed(game, now);

        List<Participant> participants = participants(game, agreed);
        Course course = game.getCourseId() == null
                ? null
                : courseRepository.findById(game.getCourseId()).orElse(null);
        LocalDate today = today(now);
        Map<String, String> files = new LinkedHashMap<>();
        files.put("README.txt", ResearchDataFiles.readme(game, participants, today));
        files.put("game.csv", ResearchDataFiles.gameCsv(game, course));
        files.put("participants.csv", ResearchDataFiles.participantsCsv(participants));
        files.put("days.csv", ResearchDataFiles.daysCsv(game, participants, list(gameStatsRepository.findAllByGameId(gameId))));

        boolean testData = agreed.isTestData();
        record(admin, gameId, recipient, now, testData, false);
        String fileName = "%shappycows-research-data-game-%d-%s.zip"
                .formatted(testData ? "TEST-DATA-NOT-FOR-RESEARCH-" : "", gameId, today);
        return new Download(fileName, ResearchDataFiles.zip(files));
    }

    /**
     * Makes the list of the names and participant identifiers of the players
     * in the research data of a game (#515), so that an admin can link their
     * homework to it, and records who made it, and who it is for. It has the
     * same players and identifiers as a file of research data made at the same
     * time, and may be made under the same conditions.
     *
     * @throws EntityNotFoundException if there is no such game
     * @throws ResearchDataRefusedException if the list may not be made yet, or
     *     nobody agreed
     */
    @Transactional
    public Download makeNamesList(User admin, long gameId, String madeFor, boolean gradesFinal, Instant now)
            throws IOException {
        Game game = findGame(gameId);
        String recipient = checkCanMake(game, madeFor, gradesFinal, now);
        Agreed agreed = agreed(game, now);

        List<Student> roster = roster(game);
        List<NamedParticipant> named = agreed.players().stream()
                .map(farmer -> new NamedParticipant(
                        agreed.identifierOf(farmer),
                        farmer.getUser().getFullName(),
                        farmer.getUser().getEmail(),
                        studentOnRoster(farmer.getUser(), roster).map(Student::getPerm).orElse(null)))
                .toList();

        boolean testData = agreed.isTestData();
        record(admin, gameId, recipient, now, testData, true);
        String fileName = "%shappycows-names-and-participant-numbers-game-%d-%s.csv"
                .formatted(testData ? "TEST-DATA-NOT-FOR-RESEARCH-" : "", gameId, today(now));
        return new Download(fileName, ResearchDataFiles.namesCsv(named).getBytes(StandardCharsets.UTF_8));
    }

    private Game findGame(long gameId) {
        return gameRepository.findById(gameId)
                .orElseThrow(() -> new EntityNotFoundException(Game.class, gameId));
    }

    private static LocalDate today(Instant now) {
        return LocalDateTime.ofInstant(now, PacificTimeUtils.ZONE).toLocalDate();
    }

    /**
     * Checks that a file of the game may be made now, and returns who it is
     * for, without spaces around it.
     */
    private static String checkCanMake(Game game, String madeFor, boolean gradesFinal, Instant now) {
        if (!game.endDateHasPassed(LocalDateTime.ofInstant(now, PacificTimeUtils.ZONE))) {
            throw new ResearchDataRefusedException(
                    "The data for game \"%s\" can be downloaded only after its last date, %s."
                            .formatted(game.getName(), game.getLastDate().toLocalDate()));
        }
        if (!gradesFinal) {
            throw new ResearchDataRefusedException(
                    ("Confirm that the grades for game \"%s\" are final. Until then, the file could tell "
                            + "the instructor who agreed.").formatted(game.getName()));
        }
        String recipient = madeFor.strip();
        if (recipient.isEmpty()) {
            throw new ResearchDataRefusedException("Say who the file is for, such as the name of the research team.");
        }
        if (recipient.length() > MAX_MADE_FOR_LENGTH) {
            throw new ResearchDataRefusedException(
                    "Who the file is for can have at most %d characters.".formatted(MAX_MADE_FOR_LENGTH));
        }
        return recipient;
    }

    /**
     * The players who agreed, with their identifiers, which new ones get now
     *
     * @throws ResearchDataRefusedException if nobody agreed
     */
    private Agreed agreed(Game game, Instant now) {
        List<ConsentDecision> allDecisions = consentDecisionRepository.findAllByGameIdOrderByIdDesc(game.getId());
        Map<Long, ConsentDecision> decisions = newestDecisions(withoutTests(game.getId(), allDecisions), now);
        List<Farmer> players = playersWhoAgreed(game, decisions);
        if (players.isEmpty()) {
            throw new ResearchDataRefusedException(
                    "No player in game \"%s\" has agreed to share their data, so there is nothing to download."
                            .formatted(game.getName())
                            + (playersWhoAgreed(game, newestDecisions(allDecisions, now)).isEmpty() ? ""
                                    : " Some agreed to a test briefing, but that doesn't count, because the game"
                                            + " has an approved one."));
        }
        Map<Long, Long> identifiers = participantNumberService.identifiers(
                game, players.stream().map(farmer -> farmer.getUser().getId()).toList(), now);
        Map<Long, ConsentBriefing> briefings = new HashMap<>();
        consentBriefingRepository
                .findAllById(players.stream().map(farmer -> decisions.get(farmer.getUser().getId()).getConsentBriefingId()).toList())
                .forEach(briefing -> briefings.put(briefing.getId(), briefing));
        List<Farmer> inOrder = players.stream()
                .sorted(Comparator.comparing(farmer -> identifiers.get(farmer.getUser().getId())))
                .toList();
        return new Agreed(inOrder, identifiers, decisions, briefings);
    }

    private void record(User admin, long gameId, String recipient, Instant now, boolean testData, boolean namesList) {
        researchDataFileRepository.save(ResearchDataFile.builder()
                .gameId(gameId)
                .madeByUserId(admin.getId())
                .madeFor(recipient)
                .madeAt(now)
                .testData(testData)
                .namesList(namesList)
                .build());
    }

    /**
     * The files made for a game, newest first, with how many players in each
     * have since changed their decision to no.
     *
     * <p>A player counts as in a file if their newest decision was yes when
     * it was made. That may count a player who was not in it, such as one
     * who had left the game, or was not on the roster. Then the file is
     * replaced without need, which does no harm.
     */
    @Transactional(readOnly = true)
    public List<ResearchDataFileInfo> listFiles(long gameId) {
        List<ConsentDecision> allDecisions = consentDecisionRepository.findAllByGameIdOrderByIdDesc(gameId);
        List<ConsentDecision> decisionsWithoutTests = withoutTests(gameId, allDecisions);
        return researchDataFileRepository.findAllByGameIdOrderByIdDesc(gameId).stream()
                .map(file -> {
                    List<ConsentDecision> decisions = file.isTestData() ? allDecisions : decisionsWithoutTests;
                    Map<Long, ConsentDecision> newestNow = newestDecisions(decisions, Instant.MAX);
                    int changedToNo = (int) newestDecisions(decisions, file.getMadeAt()).values().stream()
                            .filter(then -> then.isAgreed() && !newestNow.get(then.getUserId()).isAgreed())
                            .count();
                    String madeBy = userRepository.findById(file.getMadeByUserId())
                            .map(User::getFullName)
                            .orElse(null);
                    return new ResearchDataFileInfo(
                            file.getId(), file.getMadeAt(), madeBy, file.getMadeFor(), file.isTestData(),
                            file.isNamesList(), changedToNo);
                })
                .toList();
    }

    /**
     * How many players are left out of the file because they agreed only to a
     * test briefing, although the game has an approved one.
     *
     * @throws EntityNotFoundException if there is no such game
     */
    @Transactional(readOnly = true)
    public int countLeftOut(long gameId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new EntityNotFoundException(Game.class, gameId));
        List<ConsentDecision> decisions = consentDecisionRepository.findAllByGameIdOrderByIdDesc(gameId);
        return playersWhoAgreed(game, newestDecisions(decisions, Instant.MAX)).size()
                - playersWhoAgreed(game, newestDecisions(withoutTests(gameId, decisions), Instant.MAX)).size();
    }

    /**
     * The decisions that count (see issue #514). Once a game has an approved
     * briefing, a yes to one of its test briefings is ignored, so that a trial
     * before the approval doesn't turn the file into test data. A no always
     * counts, whichever briefing it is about.
     */
    private List<ConsentDecision> withoutTests(long gameId, List<ConsentDecision> decisions) {
        Set<Long> approved = consentBriefingRepository.findAllByGameIdOrderByAttachedAtDescIdDesc(gameId).stream()
                .filter(briefing -> !briefing.isBetaTestMode())
                .map(ConsentBriefing::getId)
                .collect(Collectors.toSet());
        return approved.isEmpty()
                ? decisions
                : decisions.stream()
                        .filter(decision -> !decision.isAgreed() || approved.contains(decision.getConsentBriefingId()))
                        .toList();
    }

    /** Each player's newest decision at a time, from decisions newest first */
    private static Map<Long, ConsentDecision> newestDecisions(List<ConsentDecision> newestFirst, Instant at) {
        Map<Long, ConsentDecision> newest = new HashMap<>();
        for (ConsentDecision decision : newestFirst) {
            if (!decision.getDecidedAt().isAfter(at)) {
                newest.putIfAbsent(decision.getUserId(), decision);
            }
        }
        return newest;
    }

    /** The students on the roster of the game's course, or null if it has no course */
    private List<Student> roster(Game game) {
        return game.getCourseId() == null
                ? null
                : list(studentRepository.findByCourseId(game.getCourseId()));
    }

    /** The players whose newest decision is yes, and who are on the roster */
    private List<Farmer> playersWhoAgreed(Game game, Map<Long, ConsentDecision> decisions) {
        List<Student> roster = roster(game);
        List<Farmer> agreed = new ArrayList<>();
        for (Farmer farmer : farmerRepository.findByGameId(game.getId())) {
            ConsentDecision decision = decisions.get(farmer.getUser().getId());
            if (decision != null && decision.isAgreed() && isOnRoster(farmer.getUser(), roster)) {
                agreed.add(farmer);
            }
        }
        return agreed;
    }

    /** Whether a player is a student on the roster, or there is no roster */
    private static boolean isOnRoster(User user, List<Student> roster) {
        return roster == null || studentOnRoster(user, roster).isPresent();
    }

    /** The player on the roster, if there is a roster and they are on it */
    private static Optional<Student> studentOnRoster(User user, List<Student> roster) {
        return roster == null
                ? Optional.empty()
                : roster.stream()
                        .filter(student -> CanonicalFormConverter.areEquivalentEmails(student.getEmail(), user.getEmail()))
                        .findFirst();
    }

    /** The players who agreed, with everything that the files say about them */
    private List<Participant> participants(Game game, Agreed agreed) {
        // The app records activity only in games that are linked to a course.
        Map<Long, List<FarmerActivity>> activities = game.getCourseId() == null
                ? null
                : farmerActivityRepository.findByFarmer_GameOrderByTimestampDesc(game).stream()
                        .collect(Collectors.groupingBy(activity -> activity.getFarmer().getUser().getId()));
        return agreed.players().stream()
                .map(farmer -> {
                    long userId = farmer.getUser().getId();
                    return new Participant(
                            agreed.identifierOf(farmer),
                            agreed.briefingOf(farmer),
                            farmer,
                            list(profitRepository.findAllByFarmer(farmer)),
                            activities == null ? null : activities.getOrDefault(userId, List.of()),
                            chatMessageRepository.countByGameIdAndUserId(game.getId(), userId));
                })
                .toList();
    }

    private static <T> List<T> list(Iterable<T> items) {
        return StreamSupport.stream(items.spliterator(), false).toList();
    }
}
