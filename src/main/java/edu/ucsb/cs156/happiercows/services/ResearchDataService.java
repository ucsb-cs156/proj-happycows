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
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes the files of research data that admins give to researchers, and keeps
 * a record of them (see issue #447 and docs/design/research-data.md).
 *
 * <p>Only players whose newest decision about the game is yes are in a file,
 * and if the game is linked to a course, only students on its roster. Their
 * participant numbers are shuffled for each file, and are not saved.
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

    /** Shuffles the participant numbers. Tests replace it, to know the order. */
    Random random = new SecureRandom();

    /** A .zip file of research data, and the name to save it under */
    public record Download(String fileName, byte[] zip) {}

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
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new EntityNotFoundException(Game.class, gameId));
        LocalDateTime pacificNow = LocalDateTime.ofInstant(now, PacificTimeUtils.ZONE);
        LocalDate today = pacificNow.toLocalDate();
        if (!game.endDateHasPassed(pacificNow)) {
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

        List<ConsentDecision> allDecisions = consentDecisionRepository.findAllByGameIdOrderByIdDesc(gameId);
        Map<Long, ConsentDecision> decisions = newestDecisions(withoutTests(gameId, allDecisions), now);
        List<Farmer> agreed = playersWhoAgreed(game, decisions);
        if (agreed.isEmpty()) {
            throw new ResearchDataRefusedException(
                    "No player in game \"%s\" has agreed to share their data, so there is nothing to download."
                            .formatted(game.getName())
                            + (playersWhoAgreed(game, newestDecisions(allDecisions, now)).isEmpty() ? ""
                                    : " Some agreed to a test briefing, but that doesn't count, because the game"
                                            + " has an approved one."));
        }
        // Only the shuffle decides the numbers, not the order of the database.
        agreed.sort(Comparator.comparing(farmer -> farmer.getUser().getId()));
        Collections.shuffle(agreed, random);

        List<Participant> participants = participants(game, agreed, decisions);
        Course course = game.getCourseId() == null
                ? null
                : courseRepository.findById(game.getCourseId()).orElse(null);
        Map<String, String> files = new LinkedHashMap<>();
        files.put("README.txt", ResearchDataFiles.readme(game, participants, today));
        files.put("game.csv", ResearchDataFiles.gameCsv(game, course));
        files.put("participants.csv", ResearchDataFiles.participantsCsv(participants));
        files.put("days.csv", ResearchDataFiles.daysCsv(game, participants, list(gameStatsRepository.findAllByGameId(gameId))));

        boolean testData = participants.stream().anyMatch(participant -> participant.briefing().isBetaTestMode());
        researchDataFileRepository.save(ResearchDataFile.builder()
                .gameId(gameId)
                .madeByUserId(admin.getId())
                .madeFor(recipient)
                .madeAt(now)
                .testData(testData)
                .build());

        String fileName = "%shappycows-research-data-game-%d-%s.zip"
                .formatted(testData ? "TEST-DATA-NOT-FOR-RESEARCH-" : "", gameId, today);
        return new Download(fileName, ResearchDataFiles.zip(files));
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
                            file.getId(), file.getMadeAt(), madeBy, file.getMadeFor(), file.isTestData(), changedToNo);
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

    /** The players whose newest decision is yes, and who are on the roster */
    private List<Farmer> playersWhoAgreed(Game game, Map<Long, ConsentDecision> decisions) {
        List<Student> roster = game.getCourseId() == null
                ? null
                : list(studentRepository.findByCourseId(game.getCourseId()));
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
        return roster == null
                || roster.stream()
                        .anyMatch(student -> CanonicalFormConverter.areEquivalentEmails(student.getEmail(), user.getEmail()));
    }

    /** The players who agreed, numbered in their shuffled order */
    private List<Participant> participants(Game game, List<Farmer> agreed, Map<Long, ConsentDecision> decisions) {
        Map<Long, ConsentBriefing> briefings = new HashMap<>();
        consentBriefingRepository
                .findAllById(agreed.stream().map(farmer -> decisions.get(farmer.getUser().getId()).getConsentBriefingId()).toList())
                .forEach(briefing -> briefings.put(briefing.getId(), briefing));
        // The app records activity only in games that are linked to a course.
        Map<Long, List<FarmerActivity>> activities = game.getCourseId() == null
                ? null
                : farmerActivityRepository.findByFarmer_GameOrderByTimestampDesc(game).stream()
                        .collect(Collectors.groupingBy(activity -> activity.getFarmer().getUser().getId()));
        return IntStream.range(0, agreed.size())
                .mapToObj(index -> {
                    Farmer farmer = agreed.get(index);
                    long userId = farmer.getUser().getId();
                    List<Profit> profits = list(profitRepository.findAllByFarmer(farmer));
                    return new Participant(
                            index + 1,
                            briefings.get(decisions.get(userId).getConsentBriefingId()),
                            farmer,
                            profits,
                            activities == null ? null : activities.getOrDefault(userId, List.of()),
                            chatMessageRepository.countByGameIdAndUserId(game.getId(), userId));
                })
                .toList();
    }

    private static <T> List<T> list(Iterable<T> items) {
        return StreamSupport.stream(items.spliterator(), false).toList();
    }
}
