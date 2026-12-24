package edu.ucsb.cs156.happiercows.helpers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.FarmerActivity;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.GameStats;
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.helpers.ResearchDataFiles.NamedParticipant;
import edu.ucsb.cs156.happiercows.helpers.ResearchDataFiles.Participant;
import edu.ucsb.cs156.happiercows.strategies.CowHealthUpdateStrategies;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

/** The files of research data (see issue #447 and docs/design/research-data.md) */
public class ResearchDataFilesTests {

    private final Game game = Game.builder()
            .name("CHEM 123 Game 1")
            .startingDate(LocalDateTime.parse("2026-10-05T00:00:00"))
            .lastDate(LocalDateTime.parse("2026-10-07T23:59:00"))
            .cowPrice(100)
            .purchaseFee(2.5)
            .sellingFee(0)
            .milkPrice(1.005)
            .startingBalance(10000)
            .capacityPerUser(50)
            .carryingCapacity(100)
            .degradationRate(0.001)
            .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
            .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
            .showLeaderboard(true)
            .showChat(false)
            .build();

    private final ConsentBriefing beta = briefing(8, "HappyCows research study", true, null);
    private final ConsentBriefing approved =
            briefing(9, "HappyCows research, version 2", false, "Protocol 2026-123");

    private static ConsentBriefing briefing(long id, String title, boolean beta, String reference) {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setId(id);
        briefing.getContent().setTitle(title);
        briefing.setBetaTestMode(beta);
        briefing.setProtocolReference(reference);
        return briefing;
    }

    private static Profit milked(String pacificTime, int cows, double health) {
        return Profit.builder().timestamp(LocalDateTime.parse(pacificTime)).numCows(cows).avgCowHealth(health).build();
    }

    private static FarmerActivity activity(String pacificTime, int type, int cows) {
        return FarmerActivity.builder().timestamp(LocalDateTime.parse(pacificTime)).activityType(type).numCows(cows).build();
    }

    private static GameStats stats(String instant, int cows, int capacity) {
        return GameStats.builder().createDate(Instant.parse(instant)).numCows(cows).effectiveCapacity(capacity).build();
    }

    // Visited on 10-04 (before the game), 10-05 twice and 10-06; bought on
    // 10-05 and 10-07; sold on 10-06. Milked twice on 10-05, listed out of
    // order, and on 10-07 with no cows left.
    private final Participant first = new Participant(
            12101,
            beta,
            Farmer.builder().totalWealth(6243.499).numOfCows(65).cowHealth(88.255)
                    .cowsBought(80).cowsSold(10).cowDeaths(5).build(),
            List.of(
                    milked("2026-10-05T16:00:00", 25, 99.5),
                    milked("2026-10-05T04:00:00", 20, 100),
                    milked("2026-10-07T04:00:00", 0, 0)),
            List.of(
                    activity("2026-10-04T12:00:00", FarmerActivity.ACTIVITY_TYPE_PLAY_PAGE_VIEW, 0),
                    activity("2026-10-05T09:00:00", FarmerActivity.ACTIVITY_TYPE_PLAY_PAGE_VIEW, 0),
                    activity("2026-10-05T09:01:00", FarmerActivity.ACTIVITY_TYPE_BUY, 10),
                    activity("2026-10-05T21:00:00", FarmerActivity.ACTIVITY_TYPE_PLAY_PAGE_VIEW, 10),
                    activity("2026-10-05T21:01:00", FarmerActivity.ACTIVITY_TYPE_BUY, 5),
                    activity("2026-10-06T10:00:00", FarmerActivity.ACTIVITY_TYPE_PLAY_PAGE_VIEW, 15),
                    activity("2026-10-06T10:01:00", FarmerActivity.ACTIVITY_TYPE_SELL, 3),
                    activity("2026-10-07T08:00:00", FarmerActivity.ACTIVITY_TYPE_BUY, 1)),
            12);

    // No cows at the end, never milked, and no record of activity
    private final Participant second = new Participant(
            12555,
            approved,
            Farmer.builder().totalWealth(8926.14).numOfCows(0).cowHealth(0)
                    .cowsBought(25).cowsSold(25).cowDeaths(0).build(),
            List.of(),
            null,
            0);

    @Test
    public void the_game_file_has_its_settings_and_course() throws IOException {
        Course course = Course.builder().code("CHEM 123").term("F26").build();

        assertEquals("""
                game,course,term,first_day,last_day,cow_price,purchase_fee,selling_fee,milk_price,starting_balance,\
                capacity_per_player,carrying_capacity,degradation_rate,below_capacity_rule,above_capacity_rule,\
                dashboard_shown,chat_shown\r
                CHEM 123 Game 1,CHEM 123,F26,2026-10-05,2026-10-07,100,2.5,0,1.01,10000,50,100,0.001,Constant,Linear,\
                yes,no\r
                """, ResearchDataFiles.gameCsv(game, course));
    }

    @Test
    public void the_game_file_has_no_course_for_a_game_without_one() throws IOException {
        game.setShowLeaderboard(false);
        game.setShowChat(true);
        game.setBelowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear);
        game.setAboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant);

        String row = ResearchDataFiles.gameCsv(game, null).split("\r\n")[1];

        assertEquals("CHEM 123 Game 1,,,2026-10-05,2026-10-07,100,2.5,0,1.01,10000,50,100,0.001,Linear,Constant,no,yes", row);
    }

    @Test
    public void the_participants_file_has_one_row_for_each() throws IOException {
        assertEquals("""
                participant,briefing,final_wealth,final_cows,final_health,cows_bought,cows_sold,cow_deaths,\
                days_visited,chat_messages\r
                12101,HappyCows research study,6243.5,65,88.26,80,10,5,3,12\r
                12555,"HappyCows research, version 2",8926.14,0,,25,25,0,,0\r
                """, ResearchDataFiles.participantsCsv(List.of(first, second)));
    }

    @Test
    public void the_days_file_has_one_row_for_each_participant_and_day() throws IOException {
        // In Pacific time, 06:30 UTC on 10-06 is still 10-05, and is the last
        // of that day: exactly at capacity, which is not over it.
        List<GameStats> stats = List.of(
                stats("2026-10-05T23:00:00Z", 120, 100),
                stats("2026-10-06T06:30:00Z", 100, 100),
                stats("2026-10-05T11:00:00Z", 90, 100),
                stats("2026-10-07T20:00:00Z", 101, 100));

        assertEquals("""
                participant,date,cows,health,visits,cows_bought,cows_sold,over_capacity\r
                12101,2026-10-05,25,99.5,2,15,0,no\r
                12101,2026-10-06,,,1,0,3,\r
                12101,2026-10-07,0,,0,1,0,yes\r
                12555,2026-10-05,,,,,,no\r
                12555,2026-10-06,,,,,,\r
                12555,2026-10-07,,,,,,yes\r
                """, ResearchDataFiles.daysCsv(game, List.of(first, second), stats));
    }

    @Test
    public void the_readme_says_first_that_beta_test_data_is_not_for_research() {
        String readme = ResearchDataFiles.readme(game, List.of(second, first), LocalDate.parse("2026-12-18"));

        assertTrue(readme.startsWith("""
                TEST DATA, NOT FOR RESEARCH. Players agreed to a consent briefing in beta test
                mode, which is only for testing the software. Do not use this data for research.

                HappyCows research data
                Game: CHEM 123 Game 1
                Made on 2026-12-18.
                Approved by the UCSB Human Subjects Committee: Protocol 2026-123

                This file has data from the players who agreed to share it for research. Each
                has a participant number: the number of the game, followed by a random
                three-digit number. It is the same in every file for this game. Please do not
                try to find out who anyone is.

                If you get a newer file for this game, delete this one and use the newer one.

                Briefings that the players agreed to:
                * "HappyCows research study", in beta test mode
                * "HappyCows research, version 2"

                Money and health are rounded to two decimal places.\
                """), readme);
        assertTrue(readme.contains("""
                participants.csv: one row for each participant
                  participant          participant number: the number of the game,
                                       followed by a random number from 100 to 999
                """), readme);
        assertTrue(readme.contains("""
                  participant          the same participant number as in participants.csv
                """), readme);
        assertTrue(readme.endsWith("at the end of the day, or empty if not recorded\n"));
    }

    @Test
    public void the_readme_of_approved_data_names_each_briefing_and_approval_once() {
        Participant another = new Participant(12987, approved, second.farmer(), List.of(), null, 0);

        String readme = ResearchDataFiles.readme(game, List.of(second, another), LocalDate.parse("2026-12-18"));

        assertTrue(readme.startsWith("""
                HappyCows research data
                Game: CHEM 123 Game 1
                Made on 2026-12-18.
                Approved by the UCSB Human Subjects Committee: Protocol 2026-123

                """), readme);
        assertTrue(readme.contains("""
                Briefings that the players agreed to:
                * "HappyCows research, version 2"

                """), readme);
        assertFalse(readme.contains("TEST DATA"));
    }

    @Test
    public void the_readme_of_beta_test_data_names_no_approval() {
        String readme = ResearchDataFiles.readme(game, List.of(first), LocalDate.parse("2026-12-18"));

        assertTrue(readme.contains("""
                Made on 2026-12-18.

                This file has data"""), readme);
        assertFalse(readme.contains("Approved by"));
    }

    @Test
    public void the_list_of_names_has_one_row_for_each_participant() throws IOException {
        assertEquals("""
                participant,name,email,student_id\r
                12101,"Gaucho, Chris",cgaucho@ucsb.edu,1234567\r
                12555,Ann Arbor,ann@example.org,\r
                """, ResearchDataFiles.namesCsv(List.of(
                        new NamedParticipant(12101, "Gaucho, Chris", "cgaucho@ucsb.edu", "1234567"),
                        new NamedParticipant(12555, "Ann Arbor", "ann@example.org", null))));
    }

    @Test
    public void the_zip_file_has_the_files_in_order() throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        files.put("README.txt", "Read me ü\n");
        files.put("game.csv", "game\r\nChem Cows\r\n");

        ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(ResearchDataFiles.zip(files)));

        ZipEntry entry = zip.getNextEntry();
        assertEquals("README.txt", entry.getName());
        assertEquals("Read me ü\n", new String(zip.readAllBytes(), StandardCharsets.UTF_8));
        assertEquals("game.csv", zip.getNextEntry().getName());
        assertEquals("game\r\nChem Cows\r\n", new String(zip.readAllBytes(), StandardCharsets.UTF_8));
        assertNull(zip.getNextEntry());
    }
}
