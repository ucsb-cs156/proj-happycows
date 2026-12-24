package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.FarmerActivity;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.GameStats;
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.entities.ResearchDataFile;
import edu.ucsb.cs156.happiercows.entities.Student;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.ResearchDataRefusedException;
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
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@ExtendWith(SpringExtension.class)
@Import(ResearchDataService.class)
@ContextConfiguration
public class ResearchDataServiceTests {
    private static final long GAME = 12L;
    private static final long COURSE = 3L;
    private static final long BETA = 8L;
    private static final long APPROVED = 9L;
    // 00:00 on 2026-10-08 in Pacific time, just after the game's last date
    private static final Instant AFTER_THE_GAME = Instant.parse("2026-10-08T07:00:00Z");

    @MockBean GameRepository gameRepository;
    @MockBean CourseRepository courseRepository;
    @MockBean StudentRepository studentRepository;
    @MockBean FarmerRepository farmerRepository;
    @MockBean ConsentDecisionRepository consentDecisionRepository;
    @MockBean ConsentBriefingRepository consentBriefingRepository;
    @MockBean ProfitRepository profitRepository;
    @MockBean FarmerActivityRepository farmerActivityRepository;
    @MockBean GameStatsRepository gameStatsRepository;
    @MockBean ChatMessageRepository chatMessageRepository;
    @MockBean ResearchDataFileRepository researchDataFileRepository;
    @MockBean UserRepository userRepository;
    @MockBean ParticipantNumberService participantNumberService;

    @Autowired ResearchDataService service;

    // The identifiers that the players get. By default, the game times 1000,
    // plus 100, plus the user id, so that a row tells who it is.
    private final Map<Long, Long> identifiers = new HashMap<>();

    private final User admin = User.builder().id(1L).email("admin@ucsb.edu").fullName("Ada Admin").build();
    private final ConsentBriefing beta = briefing(BETA, "HappyCows research study", true);
    private final ConsentBriefing approved = briefing(APPROVED, "HappyCows research, version 2", false);
    private Game game;
    private final List<ConsentDecision> decisions = new ArrayList<>();

    private static ConsentBriefing briefing(long id, String title, boolean betaTestMode) {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setId(id);
        briefing.getContent().setTitle(title);
        briefing.setBetaTestMode(betaTestMode);
        briefing.setProtocolReference(betaTestMode ? null : "Protocol 2026-123");
        return briefing;
    }

    // Each player's wealth is 100 times their user id, so a row tells who it is.
    private Farmer farmer(long userId, String email) {
        User user = User.builder().id(userId).email(email).build();
        return Farmer.builder().user(user).game(game).totalWealth(100 * userId).numOfCows(1).cowHealth(50).build();
    }

    // Decisions are given to the repository newest first, like the database.
    private void decide(long userId, boolean agreed, long briefingId, String decidedAt) {
        decisions.add(0, ConsentDecision.builder()
                .id(decisions.size() + 1)
                .userId(userId)
                .gameId(GAME)
                .consentBriefingId(briefingId)
                .agreed(agreed)
                .fullName("Signature " + userId)
                .decidedAt(Instant.parse(decidedAt))
                .build());
    }

    @BeforeEach
    void setUp() {
        game = Game.builder()
                .id(GAME)
                .name("CHEM 123 Game 1")
                .courseId(COURSE)
                .startingDate(LocalDateTime.parse("2026-10-05T00:00:00"))
                .lastDate(LocalDateTime.parse("2026-10-07T23:59:00"))
                .build();
        when(gameRepository.findById(GAME)).thenReturn(Optional.of(game));
        when(courseRepository.findById(COURSE))
                .thenReturn(Optional.of(Course.builder().id(COURSE).code("CHEM 123").term("F26").build()));
        when(consentDecisionRepository.findAllByGameIdOrderByIdDesc(GAME)).thenReturn(decisions);
        // only the briefings asked for
        when(consentBriefingRepository.findAllById(any())).thenAnswer(invocation -> {
            Iterable<Long> ids = invocation.getArgument(0);
            List<ConsentBriefing> found = new ArrayList<>();
            for (ConsentBriefing briefing : List.of(beta, approved)) {
                ids.forEach(id -> {
                    if (id == briefing.getId() && !found.contains(briefing)) {
                        found.add(briefing);
                    }
                });
            }
            return found;
        });
        when(participantNumberService.identifiers(any(), any(), any())).thenAnswer(invocation -> {
            Collection<Long> userIds = invocation.getArgument(1);
            Map<Long, Long> given = new HashMap<>();
            userIds.forEach(userId -> given.put(userId, identifiers.getOrDefault(userId, GAME * 1000 + 100 + userId)));
            return given;
        });
    }

    // Newest first, like the database
    private void attached(ConsentBriefing... briefings) {
        when(consentBriefingRepository.findAllByGameIdOrderByAttachedAtDescIdDesc(GAME)).thenReturn(List.of(briefings));
    }

    private ResearchDataService.Download makeFile() throws IOException {
        return service.makeFile(admin, GAME, "Research team", true, AFTER_THE_GAME);
    }

    private static Map<String, String> unzip(byte[] zip) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip));
        for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
            files.put(entry.getName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        return files;
    }

    /** The participant identifier and the wealth in each row of participants.csv */
    private static List<String> participantRows(Map<String, String> files) throws IOException {
        return CSVParser.parse(files.get("participants.csv"), CSVFormat.DEFAULT).getRecords().stream()
                .skip(1)
                .map(row -> row.get(0) + " " + row.get(2))
                .toList();
    }

    @Test
    public void includes_the_students_whose_newest_decision_is_yes_in_the_order_of_their_identifiers() throws IOException {
        // In the database's order, which is not by user id
        Farmer agreedLater = farmer(7, "cara@ucsb.edu");
        Farmer agreed = farmer(2, "ann@ucsb.edu");
        Farmer withdrew = farmer(3, "bo@ucsb.edu");
        Farmer neverAsked = farmer(4, "dee@ucsb.edu");
        Farmer agreedToo = farmer(5, "eve@ucsb.edu");
        Farmer teachingAssistant = farmer(6, "ta@ucsb.edu");
        when(farmerRepository.findByGameId(GAME))
                .thenReturn(List.of(agreedLater, agreed, withdrew, neverAsked, agreedToo, teachingAssistant));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(
                Student.builder().email("ann@ucsb.edu").build(),
                Student.builder().email("bo@ucsb.edu").build(),
                Student.builder().email("Cara@UCSB.edu").build(),
                Student.builder().email("dee@ucsb.edu").build(),
                Student.builder().email("eve@ucsb.edu").build()));
        decide(2, true, BETA, "2026-10-01T10:00:00Z");
        decide(3, true, BETA, "2026-10-01T10:00:00Z");
        decide(7, false, BETA, "2026-10-01T10:00:00Z");
        decide(6, true, BETA, "2026-10-01T10:00:00Z");
        decide(3, false, BETA, "2026-10-02T10:00:00Z");
        decide(7, true, APPROVED, "2026-10-03T10:00:00Z");
        // exactly when the file is made
        decide(5, true, APPROVED, "2026-10-08T07:00:00Z");

        identifiers.putAll(Map.of(7L, 12101L, 5L, 12555L, 2L, 12987L));

        Map<String, String> files = unzip(makeFile().content());

        // neither the database's order nor the order of the user ids
        assertEquals(List.of("12101 700", "12555 500", "12987 200"), participantRows(files));
        verify(participantNumberService).identifiers(game, List.of(7L, 2L, 5L), AFTER_THE_GAME);
        assertEquals(List.of("README.txt", "game.csv", "participants.csv", "days.csv"), List.copyOf(files.keySet()));
        // each with the briefing of their newest decision
        assertEquals(List.of(
                        "participant,briefing,final_wealth,final_cows,final_health,cows_bought,cows_sold,cow_deaths,"
                                + "days_visited,chat_messages",
                        "12101,\"HappyCows research, version 2\",700,1,50,0,0,0,0,0",
                        "12555,\"HappyCows research, version 2\",500,1,50,0,0,0,0,0",
                        "12987,HappyCows research study,200,1,50,0,0,0,0,0"),
                List.of(files.get("participants.csv").split("\r\n")));
    }

    @Test
    public void includes_everyone_who_agreed_in_a_game_without_a_course() throws IOException {
        game.setCourseId(null);
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(6, "ta@ucsb.edu")));
        decide(6, true, APPROVED, "2026-10-01T10:00:00Z");

        Map<String, String> files = unzip(makeFile().content());

        assertEquals(List.of("12106 600"), participantRows(files));
        // no course, and no record of activity
        assertEquals("CHEM 123 Game 1,,,2026-10-05,2026-10-07,", files.get("game.csv").split("\r\n")[1].substring(0, 40));
        assertEquals("12106,\"HappyCows research, version 2\",600,1,50,0,0,0,,0", files.get("participants.csv").split("\r\n")[1]);
        assertEquals("12106,2026-10-05,,,,,,", files.get("days.csv").split("\r\n")[1]);
        verifyNoInteractions(studentRepository, courseRepository, farmerActivityRepository);
    }

    @Test
    public void has_each_participants_milkings_activity_and_messages_and_the_game_stats() throws IOException {
        Farmer ann = farmer(2, "ann@ucsb.edu");
        Farmer bo = farmer(3, "bo@ucsb.edu");
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(ann, bo));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(
                Student.builder().email("ann@ucsb.edu").build(), Student.builder().email("bo@ucsb.edu").build()));
        decide(2, true, APPROVED, "2026-10-01T10:00:00Z");
        decide(3, true, APPROVED, "2026-10-01T10:00:00Z");
        when(profitRepository.findAllByFarmer(ann)).thenReturn(List.of(
                Profit.builder().farmer(ann).timestamp(LocalDateTime.parse("2026-10-05T04:00:00")).numCows(20)
                        .avgCowHealth(100).build()));
        when(farmerActivityRepository.findByFarmer_GameOrderByTimestampDesc(game)).thenReturn(List.of(
                FarmerActivity.builder().farmer(bo).timestamp(LocalDateTime.parse("2026-10-06T09:00:00"))
                        .activityType(FarmerActivity.ACTIVITY_TYPE_PLAY_PAGE_VIEW).build(),
                FarmerActivity.builder().farmer(ann).timestamp(LocalDateTime.parse("2026-10-05T09:00:00"))
                        .activityType(FarmerActivity.ACTIVITY_TYPE_BUY).numCows(20).build()));
        when(chatMessageRepository.countByGameIdAndUserId(GAME, 2L)).thenReturn(12L);
        when(gameStatsRepository.findAllByGameId(GAME)).thenReturn(List.of(
                GameStats.builder().createDate(Instant.parse("2026-10-05T11:00:00Z")).numCows(200).effectiveCapacity(100)
                        .build()));

        Map<String, String> files = unzip(makeFile().content());

        List<String> participants = List.of(files.get("participants.csv").split("\r\n"));
        assertEquals("12102,\"HappyCows research, version 2\",200,1,50,0,0,0,0,12", participants.get(1));
        assertEquals("12103,\"HappyCows research, version 2\",300,1,50,0,0,0,1,0", participants.get(2));
        assertEquals(List.of(
                        "participant,date,cows,health,visits,cows_bought,cows_sold,over_capacity",
                        "12102,2026-10-05,20,100,0,20,0,yes",
                        "12102,2026-10-06,,,0,0,0,",
                        "12102,2026-10-07,,,0,0,0,",
                        "12103,2026-10-05,,,0,0,0,yes",
                        "12103,2026-10-06,,,1,0,0,",
                        "12103,2026-10-07,,,0,0,0,"),
                List.of(files.get("days.csv").split("\r\n")));
        assertEquals("CHEM 123 Game 1,CHEM 123,F26,", files.get("game.csv").split("\r\n")[1].substring(0, 29));
        assertTrue(files.get("README.txt").startsWith("""
                HappyCows research data
                Game: CHEM 123 Game 1
                Made on 2026-10-08.
                Approved by the UCSB Human Subjects Committee: Protocol 2026-123
                """));
    }

    @Test
    public void records_who_made_the_file_and_who_it_is_for() throws IOException {
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(2, "ann@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, true, APPROVED, "2026-10-01T10:00:00Z");

        ResearchDataService.Download download =
                service.makeFile(admin, GAME, "  Research team  ", true, AFTER_THE_GAME);

        assertEquals("happycows-research-data-game-12-2026-10-08.zip", download.fileName());
        ArgumentCaptor<ResearchDataFile> saved = ArgumentCaptor.forClass(ResearchDataFile.class);
        verify(researchDataFileRepository).save(saved.capture());
        assertEquals(ResearchDataFile.builder().gameId(GAME).madeByUserId(1L).madeFor("Research team")
                .madeAt(AFTER_THE_GAME).testData(false).build(), saved.getValue());
    }

    @Test
    public void marks_beta_test_data_in_the_file_name_and_the_record() throws IOException {
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(2, "ann@ucsb.edu"), farmer(3, "bo@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(
                Student.builder().email("ann@ucsb.edu").build(), Student.builder().email("bo@ucsb.edu").build()));
        decide(2, true, APPROVED, "2026-10-01T10:00:00Z");
        decide(3, true, BETA, "2026-10-01T10:00:00Z");

        ResearchDataService.Download download = makeFile();

        assertEquals("TEST-DATA-NOT-FOR-RESEARCH-happycows-research-data-game-12-2026-10-08.zip", download.fileName());
        assertEquals("TEST DATA, NOT FOR RESEARCH.", unzip(download.content()).get("README.txt").substring(0, 28));
        ArgumentCaptor<ResearchDataFile> saved = ArgumentCaptor.forClass(ResearchDataFile.class);
        verify(researchDataFileRepository).save(saved.capture());
        assertEquals(true, saved.getValue().isTestData());
    }

    @Test
    public void refuses_a_game_that_does_not_exist() {
        assertThrows(EntityNotFoundException.class,
                () -> service.makeFile(admin, 13L, "Research team", true, AFTER_THE_GAME));
    }

    @Test
    public void refuses_until_the_last_date_has_passed_in_pacific_time() {
        // 23:59 on the last date, in Pacific time
        ResearchDataRefusedException refused = assertThrows(ResearchDataRefusedException.class,
                () -> service.makeFile(admin, GAME, "Research team", true, Instant.parse("2026-10-08T06:59:00Z")));

        assertEquals("The data for game \"CHEM 123 Game 1\" can be downloaded only after its last date, 2026-10-07.",
                refused.getMessage());
        verifyNoInteractions(farmerRepository, researchDataFileRepository);
    }

    @Test
    public void refuses_until_the_admin_confirms_that_grades_are_final() {
        ResearchDataRefusedException refused = assertThrows(ResearchDataRefusedException.class,
                () -> service.makeFile(admin, GAME, "Research team", false, AFTER_THE_GAME));

        assertEquals("Confirm that the grades for game \"CHEM 123 Game 1\" are final. Until then, the file could tell "
                + "the instructor who agreed.", refused.getMessage());
        verifyNoInteractions(farmerRepository, researchDataFileRepository);
    }

    @Test
    public void refuses_a_file_without_saying_who_it_is_for() {
        ResearchDataRefusedException refused = assertThrows(ResearchDataRefusedException.class,
                () -> service.makeFile(admin, GAME, "   ", true, AFTER_THE_GAME));

        assertEquals("Say who the file is for, such as the name of the research team.", refused.getMessage());
    }

    @Test
    public void says_who_the_file_is_for_in_at_most_255_characters() throws IOException {
        ResearchDataRefusedException refused = assertThrows(ResearchDataRefusedException.class,
                () -> service.makeFile(admin, GAME, "x".repeat(256), true, AFTER_THE_GAME));
        assertEquals("Who the file is for can have at most 255 characters.", refused.getMessage());

        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(2, "ann@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, true, APPROVED, "2026-10-01T10:00:00Z");
        service.makeFile(admin, GAME, "x".repeat(255), true, AFTER_THE_GAME);
        verify(researchDataFileRepository).save(any());
    }

    @Test
    public void refuses_when_nobody_agreed() {
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(2, "ann@ucsb.edu"), farmer(3, "bo@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, false, APPROVED, "2026-10-01T10:00:00Z");

        ResearchDataRefusedException refused = assertThrows(ResearchDataRefusedException.class, this::makeFile);

        assertEquals("No player in game \"CHEM 123 Game 1\" has agreed to share their data, so there is nothing to "
                + "download.", refused.getMessage());
        verify(researchDataFileRepository, never()).save(any());
        verifyNoInteractions(participantNumberService);
    }

    @Test
    public void lists_the_files_with_the_players_in_each_who_have_changed_to_no() {
        // T1 < T2 (the first file) < T3 < T4 < T5 < T6 (the second file) < T7
        String t1 = "2026-10-09T10:00:00Z", t2 = "2026-10-10T10:00:00Z", t3 = "2026-10-11T10:00:00Z",
                t4 = "2026-10-12T10:00:00Z", t5 = "2026-10-13T10:00:00Z", t6 = "2026-10-14T10:00:00Z",
                t7 = "2026-10-15T10:00:00Z";
        decide(1, true, APPROVED, t1); // in the first file, then no
        decide(2, true, APPROVED, t1); // in both files, still yes
        decide(6, true, APPROVED, t1); // in the first file, then no, then yes again
        decide(5, true, APPROVED, t2); // exactly when the first file was made, then no
        decide(1, false, APPROVED, t3);
        decide(5, false, APPROVED, t3);
        decide(6, false, APPROVED, t3);
        decide(6, true, APPROVED, t4);
        decide(4, true, APPROVED, t5); // in the second file, then no
        decide(4, false, APPROVED, t7);
        when(researchDataFileRepository.findAllByGameIdOrderByIdDesc(GAME)).thenReturn(List.of(
                ResearchDataFile.builder().id(31).gameId(GAME).madeByUserId(1L).madeFor("Second team")
                        .madeAt(Instant.parse(t6)).testData(true).build(),
                ResearchDataFile.builder().id(30).gameId(GAME).madeByUserId(9L).madeFor("First team")
                        .madeAt(Instant.parse(t2)).namesList(true).build()));
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(userRepository.findById(9L)).thenReturn(Optional.of(User.builder().id(9L).fullName("Bea Admin").build()));

        assertEquals(List.of(
                        new ResearchDataFileInfo(31, Instant.parse(t6), "Ada Admin", "Second team", true, false, 1),
                        new ResearchDataFileInfo(30, Instant.parse(t2), "Bea Admin", "First team", false, true, 2)),
                service.listFiles(GAME));
    }

    @Test
    public void only_a_yes_to_an_approved_briefing_counts_once_the_game_has_one() throws IOException {
        attached(approved, beta);
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(
                farmer(2, "ann@ucsb.edu"), farmer(3, "bo@ucsb.edu"), farmer(4, "dee@ucsb.edu"),
                farmer(5, "eve@ucsb.edu"), farmer(6, "ta@ucsb.edu"), farmer(7, "cara@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(Stream.of("ann", "bo", "dee", "eve", "cara")
                .map(name -> Student.builder().email(name + "@ucsb.edu").build())
                .toList());
        decide(2, true, BETA, "2026-10-01T10:00:00Z"); // only the test
        decide(3, true, BETA, "2026-10-01T10:00:00Z"); // both
        decide(3, true, APPROVED, "2026-10-02T10:00:00Z");
        decide(4, true, APPROVED, "2026-10-02T10:00:00Z"); // then no, about the test
        decide(4, false, BETA, "2026-10-03T10:00:00Z");
        decide(5, true, BETA, "2026-10-01T10:00:00Z"); // then no, about the approved one
        decide(5, false, APPROVED, "2026-10-02T10:00:00Z");
        decide(6, true, BETA, "2026-10-01T10:00:00Z"); // only the test, but not a student
        decide(7, false, BETA, "2026-10-01T10:00:00Z"); // first no, then only the test
        decide(7, true, BETA, "2026-10-02T10:00:00Z");

        ResearchDataService.Download download = makeFile();

        Map<String, String> files = unzip(download.content());
        assertEquals(List.of("12103 300"), participantRows(files));
        assertEquals("12103,\"HappyCows research, version 2\",300,1,50,0,0,0,0,0", files.get("participants.csv").split("\r\n")[1]);
        assertFalse(files.get("README.txt").contains("TEST DATA"));
        assertEquals("happycows-research-data-game-12-2026-10-08.zip", download.fileName());
        ArgumentCaptor<ResearchDataFile> saved = ArgumentCaptor.forClass(ResearchDataFile.class);
        verify(researchDataFileRepository).save(saved.capture());
        assertFalse(saved.getValue().isTestData());
        assertEquals(2, service.countLeftOut(GAME));
    }

    @Test
    public void a_yes_to_a_test_after_the_approved_briefing_does_not_replace_the_real_one() throws IOException {
        attached(beta, approved);
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(2, "ann@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, true, APPROVED, "2026-10-01T10:00:00Z");
        decide(2, true, BETA, "2026-10-02T10:00:00Z");

        ResearchDataService.Download download = makeFile();

        assertEquals("happycows-research-data-game-12-2026-10-08.zip", download.fileName());
        assertEquals(0, service.countLeftOut(GAME));
    }

    @Test
    public void says_that_test_answers_do_not_count_when_there_are_no_others() {
        attached(approved, beta);
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(2, "ann@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, true, BETA, "2026-10-01T10:00:00Z");

        ResearchDataRefusedException refused = assertThrows(ResearchDataRefusedException.class, this::makeFile);

        assertEquals("No player in game \"CHEM 123 Game 1\" has agreed to share their data, so there is nothing to "
                + "download. Some agreed to a test briefing, but that doesn't count, because the game has an approved "
                + "one.", refused.getMessage());
        verify(researchDataFileRepository, never()).save(any());
    }

    @Test
    public void a_game_that_had_only_test_briefings_still_gives_test_data() throws IOException {
        attached(beta);
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(farmer(2, "ann@ucsb.edu")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, true, BETA, "2026-10-01T10:00:00Z");

        assertEquals("TEST-DATA-NOT-FOR-RESEARCH-happycows-research-data-game-12-2026-10-08.zip", makeFile().fileName());
        assertEquals(0, service.countLeftOut(GAME));
    }

    @Test
    public void counts_nobody_as_left_out_of_a_game_that_does_not_exist() {
        assertThrows(EntityNotFoundException.class, () -> service.countLeftOut(13L));
    }

    @Test
    public void only_a_test_file_counts_the_players_who_changed_from_a_test_yes_to_no() {
        attached(approved, beta);
        String asked = "2026-10-09T10:00:00Z", made = "2026-10-10T10:00:00Z", changed = "2026-10-11T10:00:00Z";
        decide(2, true, BETA, asked);
        decide(3, true, APPROVED, asked);
        decide(4, true, BETA, asked);
        decide(2, false, APPROVED, changed);
        decide(3, false, APPROVED, changed);
        decide(4, true, APPROVED, changed);
        when(researchDataFileRepository.findAllByGameIdOrderByIdDesc(GAME)).thenReturn(List.of(
                ResearchDataFile.builder().id(31).gameId(GAME).madeByUserId(1L).madeFor("Research team")
                        .madeAt(Instant.parse(made)).build(),
                ResearchDataFile.builder().id(30).gameId(GAME).madeByUserId(1L).madeFor("A trial")
                        .madeAt(Instant.parse(made)).testData(true).build()));
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertEquals(List.of(
                        new ResearchDataFileInfo(31, Instant.parse(made), "Ada Admin", "Research team", false, false, 1),
                        new ResearchDataFileInfo(30, Instant.parse(made), "Ada Admin", "A trial", true, false, 2)),
                service.listFiles(GAME));
    }

    // The list of names and participant identifiers (#515)

    private Farmer named(long userId, String email, String fullName) {
        Farmer farmer = farmer(userId, email);
        farmer.getUser().setFullName(fullName);
        return farmer;
    }

    private static List<String> lines(ResearchDataService.Download download) {
        return List.of(new String(download.content(), StandardCharsets.UTF_8).split("\r\n"));
    }

    @Test
    public void the_list_of_names_has_the_same_players_and_identifiers_as_the_file() throws IOException {
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(
                named(7, "cara@ucsb.edu", "Cara Chen"), named(2, "ann@ucsb.edu", "Ann Lee"),
                named(3, "bo@ucsb.edu", "Bo Diaz")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(
                Student.builder().email("ann@ucsb.edu").perm("1234567").build(),
                Student.builder().email("bo@ucsb.edu").perm("2345678").build(),
                Student.builder().email("Cara@UCSB.edu").perm("7654321").build()));
        decide(2, true, APPROVED, "2026-10-01T10:00:00Z");
        decide(7, true, APPROVED, "2026-10-01T10:00:00Z");
        decide(3, false, APPROVED, "2026-10-01T10:00:00Z");
        identifiers.putAll(Map.of(7L, 12101L, 2L, 12987L));

        ResearchDataService.Download list =
                service.makeNamesList(admin, GAME, "  Homework linker  ", true, AFTER_THE_GAME);

        assertEquals("happycows-names-and-participant-numbers-game-12-2026-10-08.csv", list.fileName());
        assertEquals(List.of(
                        "participant,name,email,student_id",
                        "12101,Cara Chen,cara@ucsb.edu,7654321",
                        "12987,Ann Lee,ann@ucsb.edu,1234567"),
                lines(list));
        verify(participantNumberService).identifiers(game, List.of(7L, 2L), AFTER_THE_GAME);
        ArgumentCaptor<ResearchDataFile> saved = ArgumentCaptor.forClass(ResearchDataFile.class);
        verify(researchDataFileRepository).save(saved.capture());
        assertEquals(ResearchDataFile.builder().gameId(GAME).madeByUserId(1L).madeFor("Homework linker")
                .madeAt(AFTER_THE_GAME).testData(false).namesList(true).build(), saved.getValue());

        assertEquals(List.of("12101 700", "12987 200"), participantRows(unzip(makeFile().content())));
    }

    @Test
    public void the_list_of_names_of_a_game_without_a_course_has_no_student_ids() throws IOException {
        game.setCourseId(null);
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(named(6, "ta@ucsb.edu", "Tess Assistant")));
        decide(6, true, APPROVED, "2026-10-01T10:00:00Z");

        ResearchDataService.Download list =
                service.makeNamesList(admin, GAME, "Homework linker", true, AFTER_THE_GAME);

        assertEquals(List.of("participant,name,email,student_id", "12106,Tess Assistant,ta@ucsb.edu,"), lines(list));
        verifyNoInteractions(studentRepository);
    }

    @Test
    public void marks_a_list_of_names_of_test_data() throws IOException {
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(named(2, "ann@ucsb.edu", "Ann Lee")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, true, BETA, "2026-10-01T10:00:00Z");

        ResearchDataService.Download list =
                service.makeNamesList(admin, GAME, "Homework linker", true, AFTER_THE_GAME);

        assertEquals("TEST-DATA-NOT-FOR-RESEARCH-happycows-names-and-participant-numbers-game-12-2026-10-08.csv",
                list.fileName());
        // a student without a perm number on the roster
        assertEquals("12102,Ann Lee,ann@ucsb.edu,", lines(list).get(1));
        ArgumentCaptor<ResearchDataFile> saved = ArgumentCaptor.forClass(ResearchDataFile.class);
        verify(researchDataFileRepository).save(saved.capture());
        assertTrue(saved.getValue().isTestData());
        assertTrue(saved.getValue().isNamesList());
    }

    @Test
    public void refuses_a_list_of_names_under_the_same_conditions_as_the_file() {
        when(farmerRepository.findByGameId(GAME)).thenReturn(List.of(named(2, "ann@ucsb.edu", "Ann Lee")));
        when(studentRepository.findByCourseId(COURSE)).thenReturn(List.of(Student.builder().email("ann@ucsb.edu").build()));
        decide(2, false, APPROVED, "2026-10-01T10:00:00Z");

        assertThrows(EntityNotFoundException.class,
                () -> service.makeNamesList(admin, 13L, "Homework linker", true, AFTER_THE_GAME));
        assertEquals("The data for game \"CHEM 123 Game 1\" can be downloaded only after its last date, 2026-10-07.",
                assertThrows(ResearchDataRefusedException.class, () -> service.makeNamesList(
                        admin, GAME, "Homework linker", true, Instant.parse("2026-10-08T06:59:00Z"))).getMessage());
        assertEquals("Confirm that the grades for game \"CHEM 123 Game 1\" are final. Until then, the file could tell "
                        + "the instructor who agreed.",
                assertThrows(ResearchDataRefusedException.class, () -> service.makeNamesList(
                        admin, GAME, "Homework linker", false, AFTER_THE_GAME)).getMessage());
        assertEquals("Say who the file is for, such as the name of the research team.",
                assertThrows(ResearchDataRefusedException.class, () -> service.makeNamesList(
                        admin, GAME, " ", true, AFTER_THE_GAME)).getMessage());
        assertEquals("No player in game \"CHEM 123 Game 1\" has agreed to share their data, so there is nothing to "
                        + "download.",
                assertThrows(ResearchDataRefusedException.class, () -> service.makeNamesList(
                        admin, GAME, "Homework linker", true, AFTER_THE_GAME)).getMessage());
        verifyNoInteractions(participantNumberService, researchDataFileRepository);
    }
}
