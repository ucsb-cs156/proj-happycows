package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.ucsb.cs156.happiercows.entities.ChatMessage;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.FarmerActivity;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.entities.Student;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.ChatMessageRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentDecisionRepository;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerActivityRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;
import edu.ucsb.cs156.happiercows.repositories.StudentRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.utilities.PacificTimeUtils;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// The research data that admins download, with the real endpoints and
// database (see issue #447). Only the students who agreed are in it, without
// anything that names them, and a later no shows which files to replace. Their
// identifiers stay the same, and the list of names, which only admins get,
// tells who has which (#515).
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class ResearchDataIT {

    private static final String ADMIN = "admin@ucsb.edu";
    private static final String OWNER = "owner@ucsb.edu";

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired GameRepository gameRepository;
    @Autowired FarmerRepository farmerRepository;
    @Autowired ConsentBriefingRepository consentBriefingRepository;
    @Autowired ConsentDecisionRepository consentDecisionRepository;
    @Autowired ProfitRepository profitRepository;
    @Autowired FarmerActivityRepository farmerActivityRepository;
    @Autowired ChatMessageRepository chatMessageRepository;

    private final List<User> everyone = new ArrayList<>();
    private Game game;
    private long briefing;
    private User ann;

    @BeforeEach
    void setUp() {
        userRepository.save(User.builder().email(ADMIN).fullName("Ada Admin").admin(true).build());
        User owner = userRepository.save(User.builder().email(OWNER).fullName("Olga Owner").instructor(true).build());
        Course course = courseRepository.save(Course.builder()
                .code("CHEM 123").name("Cows").term("F26").ownerId(owner.getId()).build());
        ConsentBriefing consentBriefing = new ConsentBriefing();
        consentBriefing.setOwnerId(owner.getId());
        consentBriefing.setBetaTestMode(false);
        consentBriefing.setProtocolReference("Protocol 2026-123");
        consentBriefing.getContent().setTitle("HappyCows research study");
        briefing = consentBriefingRepository.save(consentBriefing).getId();
        LocalDate lastDate = LocalDate.now(PacificTimeUtils.ZONE).minusDays(2);
        game = gameRepository.save(Game.builder()
                .name("CHEM 123 Game 1")
                .ownerId(owner.getId())
                .courseId(course.getId())
                .consentBriefingId(briefing)
                .startingDate(lastDate.minusDays(2).atStartOfDay())
                .lastDate(lastDate.atTime(23, 59))
                .build());

        // Students on the roster who agreed, said no, or never answered, and
        // a teaching assistant, who agreed but is not on the roster
        ann = player("Ann Agreed", "ann@ucsb.edu", 1111.11, true);
        player("Bo Declined", "bo@ucsb.edu", 2222.22, false);
        player("Cy Silent", "cy@ucsb.edu", 3333.33, null);
        player("Dee Agreed", "dee@ucsb.edu", 4444.44, true);
        User ta = player("Tad Assistant", "tad@ucsb.edu", 5555.55, true);
        for (User user : everyone) {
            if (user != ta) {
                studentRepository.save(Student.builder().courseId(course.getId()).email(user.getEmail())
                        .firstMiddleName(user.getFullName().split(" ")[0]).lastName(user.getFullName().split(" ")[1])
                        .perm("perm-" + user.getId()).build());
            }
        }
        Farmer annFarmer = farmerRepository.findByGameIdAndUserId(game.getId(), ann.getId()).orElseThrow();
        profitRepository.save(Profit.builder().farmer(annFarmer).numCows(20).avgCowHealth(99.5)
                .timestamp(lastDate.atTime(4, 0)).build());
        long annsStudentId = studentRepository.findByCourseIdAndEmail(course.getId(), ann.getEmail())
                .iterator().next().getId();
        farmerActivityRepository.save(FarmerActivity.builder().farmer(annFarmer).studentId(annsStudentId)
                .activityType(FarmerActivity.ACTIVITY_TYPE_BUY).numCows(20).timestamp(lastDate.atTime(9, 0)).build());
        chatMessageRepository.save(ChatMessage.builder().gameId(game.getId()).userId(ann.getId())
                .message("Hello from Ann").build());
        chatMessageRepository.save(ChatMessage.builder().gameId(game.getId()).userId(ann.getId())
                .message("Ann again").build());
        chatMessageRepository.save(ChatMessage.builder().gameId(game.getId()).userId(everyone.get(1).getId())
                .message("Bo says no").build());
    }

    private User player(String fullName, String email, double wealth, Boolean agreed) {
        User user = userRepository.save(User.builder().email(email).fullName(fullName)
                .givenName(fullName.split(" ")[0]).familyName(fullName.split(" ")[1]).build());
        everyone.add(user);
        farmerRepository.save(Farmer.builder().user(user).game(game).username(fullName)
                .totalWealth(wealth).numOfCows(20).cowHealth(99.5).build());
        if (agreed != null) {
            consentDecisionRepository.save(ConsentDecision.builder().userId(user.getId()).gameId(game.getId())
                    .consentBriefingId(briefing).agreed(agreed).fullName(fullName)
                    .decidedAt(Instant.now().minus(10, ChronoUnit.DAYS)).build());
        }
        return user;
    }

    private ResultActions as(String email, MockHttpServletRequestBuilder request, String... roles) throws Exception {
        SimpleGrantedAuthority[] authorities = Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toArray(SimpleGrantedAuthority[]::new);
        return mockMvc.perform(request.with(csrf()).with(oauth2Login()
                .authorities(authorities)
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                })));
    }

    private MockHttpServletRequestBuilder makeFile(String gradesFinal) {
        return post("/api/admin/research-data/file").param("gameId", String.valueOf(game.getId()))
                .param("madeFor", "Research team").param("gradesFinal", gradesFinal);
    }

    private MockHttpServletRequestBuilder makeNamesList() {
        return post("/api/admin/research-data/names").param("gameId", String.valueOf(game.getId()))
                .param("madeFor", "Homework linker").param("gradesFinal", "true");
    }

    private List<CSVRecord> namesList() throws Exception {
        return rows(as(ADMIN, makeNamesList(), "USER", "ADMIN")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** The identifiers of the participants, by their final wealth */
    private static Map<String, String> identifiersByWealth(List<CSVRecord> participants) {
        Map<String, String> identifiers = new LinkedHashMap<>();
        participants.forEach(row -> identifiers.put(row.get("final_wealth"), row.get("participant")));
        return identifiers;
    }

    /** Whether an identifier is this game's number, followed by three digits from 100 */
    private boolean isIdentifierOfTheGame(String identifier) {
        long number = Long.parseLong(identifier) - game.getId() * 1000;
        return number >= 100 && number <= 999;
    }

    private Map<String, String> download() throws Exception {
        byte[] zip = as(ADMIN, makeFile("true"), "USER", "ADMIN")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        Map<String, String> files = new LinkedHashMap<>();
        ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip));
        for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
            files.put(entry.getName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        return files;
    }

    private static List<CSVRecord> rows(String csv) throws Exception {
        return CSVParser.parse(csv, CSVFormat.DEFAULT.builder().setHeader().build()).getRecords();
    }

    @Test
    public void the_instructor_who_owns_the_game_gets_nothing() throws Exception {
        as(OWNER, makeFile("true"), "USER", "INSTRUCTOR").andExpect(status().isForbidden());
        as(OWNER, makeNamesList(), "USER", "INSTRUCTOR").andExpect(status().isForbidden());
        as(OWNER, get("/api/admin/research-data/files").param("gameId", String.valueOf(game.getId())),
                "USER", "INSTRUCTOR").andExpect(status().isForbidden());
    }

    @Test
    public void an_admin_must_confirm_that_grades_are_final() throws Exception {
        as(ADMIN, makeFile("false"), "USER", "ADMIN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("ResearchDataRefusedException"));
        as(ADMIN, get("/api/admin/research-data/files").param("gameId", String.valueOf(game.getId())), "USER", "ADMIN")
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    public void the_file_has_only_the_students_who_agreed_and_nothing_that_names_anyone() throws Exception {
        Map<String, String> files = download();

        List<CSVRecord> participants = rows(files.get("participants.csv"));
        List<String> identifiers = participants.stream().map(row -> row.get("participant")).toList();
        assertEquals(2, identifiers.size());
        assertTrue(identifiers.stream().allMatch(this::isIdentifierOfTheGame), identifiers.toString());
        assertTrue(Long.parseLong(identifiers.get(0)) < Long.parseLong(identifiers.get(1)), identifiers.toString());
        assertEquals(List.of("1111.11", "4444.44"),
                participants.stream().map(row -> row.get("final_wealth")).sorted().toList());
        CSVRecord annsRow = participants.stream().filter(row -> row.get("final_wealth").equals("1111.11"))
                .findFirst().orElseThrow();
        assertEquals("2", annsRow.get("chat_messages"));
        assertEquals("HappyCows research study", annsRow.get("briefing"));
        List<CSVRecord> days = rows(files.get("days.csv"));
        assertEquals(2 * 3, days.size());
        CSVRecord annsLastDay = days.stream()
                .filter(row -> row.get("participant").equals(annsRow.get("participant")))
                .toList().get(2);
        assertEquals(List.of("20", "99.5", "0", "20", "0"), List.of(annsLastDay.get("cows"), annsLastDay.get("health"),
                annsLastDay.get("visits"), annsLastDay.get("cows_bought"), annsLastDay.get("cows_sold")));
        assertEquals("CHEM 123", rows(files.get("game.csv")).get(0).get("course"));
        String everything = String.join("\n", files.values());
        for (User user : everyone) {
            for (String identifying : List.of(user.getEmail(), user.getFullName(), user.getGivenName(),
                    user.getFamilyName(), "perm-" + user.getId())) {
                assertFalse(everything.contains(identifying), identifying);
            }
        }
        for (String declined : List.of("2222.22", "3333.33", "5555.55", "Bo says no", "Hello from Ann")) {
            assertFalse(everything.contains(declined), declined);
        }
    }

    @Test
    public void after_a_player_changes_to_no_the_old_file_is_marked_and_the_next_leaves_them_out() throws Exception {
        Map<String, String> first = identifiersByWealth(rows(download().get("participants.csv")));
        String files = "/api/admin/research-data/files";
        as(ADMIN, get(files).param("gameId", String.valueOf(game.getId())), "USER", "ADMIN")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].madeBy").value("Ada Admin"))
                .andExpect(jsonPath("$[0].madeFor").value("Research team"))
                .andExpect(jsonPath("$[0].testData").value(false))
                .andExpect(jsonPath("$[0].playersWhoChangedToNo").value(0));

        // Ann changes her mind on her profile page.
        as(ann.getEmail(), post("/api/consent-decisions").contentType("application/json").content("""
                {"gameId": %d, "consentBriefingId": %d, "agreed": false, "fullName": "Ann Agreed"}
                """.formatted(game.getId(), briefing)), "USER").andExpect(status().isOk());

        as(ADMIN, get(files).param("gameId", String.valueOf(game.getId())), "USER", "ADMIN")
                .andExpect(jsonPath("$[0].playersWhoChangedToNo").value(1));
        List<CSVRecord> participants = rows(download().get("participants.csv"));
        assertEquals(List.of("4444.44"), participants.stream().map(row -> row.get("final_wealth")).toList());
        // Dee keeps her identifier.
        assertEquals(first.get("4444.44"), participants.get(0).get("participant"));
        as(ADMIN, get(files).param("gameId", String.valueOf(game.getId())), "USER", "ADMIN")
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].playersWhoChangedToNo").value(0))
                .andExpect(jsonPath("$[1].playersWhoChangedToNo").value(1));
    }

    @Test
    public void the_list_of_names_tells_an_admin_who_has_which_identifier() throws Exception {
        Map<String, String> identifiers = identifiersByWealth(rows(download().get("participants.csv")));

        List<CSVRecord> names = namesList();

        assertEquals(List.of("participant", "name", "email", "student_id"), names.get(0).getParser().getHeaderNames());
        Map<String, User> players = Map.of("1111.11", ann, "4444.44", everyone.get(3));
        assertEquals(
                players.keySet().stream().map(identifiers::get).sorted().toList(),
                names.stream().map(row -> row.get("participant")).toList());
        players.forEach((wealth, user) -> {
            CSVRecord row = names.stream().filter(name -> name.get("participant").equals(identifiers.get(wealth)))
                    .findFirst().orElseThrow();
            assertEquals(List.of(user.getFullName(), user.getEmail(), "perm-" + user.getId()),
                    List.of(row.get("name"), row.get("email"), row.get("student_id")));
        });
        // The same again, and the file that comes after it
        assertEquals(names.toString(), namesList().toString());
        assertEquals(identifiers, identifiersByWealth(rows(download().get("participants.csv"))));
        as(ADMIN, get("/api/admin/research-data/files").param("gameId", String.valueOf(game.getId())), "USER", "ADMIN")
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].namesList").value(false))
                .andExpect(jsonPath("$[1].namesList").value(true))
                .andExpect(jsonPath("$[1].madeFor").value("Homework linker"))
                .andExpect(jsonPath("$[3].namesList").value(false));
    }

    @Test
    public void the_list_of_names_can_come_first_and_the_file_has_its_identifiers() throws Exception {
        List<String> listed = namesList().stream().map(row -> row.get("participant")).toList();

        List<String> inTheFile = rows(download().get("participants.csv")).stream()
                .map(row -> row.get("participant")).toList();

        assertEquals(listed, inTheFile);
    }

    // The game was tried out with a test briefing before the approved one (see
    // issue #514).
    @Test
    public void a_yes_to_the_test_briefing_does_not_count_after_the_approval() throws Exception {
        ConsentBriefing approved = consentBriefingRepository.findById(briefing).orElseThrow();
        approved.setGameId(game.getId());
        approved.setAttachedAt(Instant.now().minus(15, ChronoUnit.DAYS));
        consentBriefingRepository.save(approved);
        ConsentBriefing test = new ConsentBriefing();
        test.setOwnerId(approved.getOwnerId());
        test.setBetaTestMode(true);
        test.setGameId(game.getId());
        test.setAttachedAt(Instant.now().minus(30, ChronoUnit.DAYS));
        test.getContent().setTitle("A trial");
        long testBriefing = consentBriefingRepository.save(test).getId();
        // Ann answered both, and Cy only the test.
        for (User user : List.of(ann, everyone.get(2))) {
            consentDecisionRepository.save(ConsentDecision.builder().userId(user.getId()).gameId(game.getId())
                    .consentBriefingId(testBriefing).agreed(true).fullName(user.getFullName())
                    .decidedAt(Instant.now().minus(20, ChronoUnit.DAYS)).build());
        }

        as(ADMIN, get("/api/admin/research-data/left-out").param("gameId", String.valueOf(game.getId())), "USER", "ADMIN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));
        Map<String, String> files = download();

        assertEquals(List.of("1111.11", "4444.44"),
                rows(files.get("participants.csv")).stream().map(row -> row.get("final_wealth")).sorted().toList());
        assertFalse(files.get("README.txt").contains("TEST DATA"));
        as(ADMIN, get("/api/admin/research-data/files").param("gameId", String.valueOf(game.getId())), "USER", "ADMIN")
                .andExpect(jsonPath("$[0].testData").value(false));
    }

    @Test
    public void a_game_that_has_not_ended_is_refused() throws Exception {
        game.setLastDate(LocalDateTime.now(PacificTimeUtils.ZONE).plusDays(1));
        gameRepository.save(game);

        as(ADMIN, makeFile("true"), "USER", "ADMIN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("ResearchDataRefusedException"));
    }
}
