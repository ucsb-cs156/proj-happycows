package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.jdbc.core.JdbcTemplate;

import edu.ucsb.cs156.happiercows.entities.ChatMessage;
import edu.ucsb.cs156.happiercows.entities.Report;
import edu.ucsb.cs156.happiercows.entities.ReportLine;
import edu.ucsb.cs156.happiercows.strategies.CowHealthUpdateStrategies;

/**
 * The times of chat messages, reports and report lines are moments, stored
 * with their time zone, as the times of game stats are (see issue #325). This
 * runs against a database built by the Liquibase migrations, so it also checks
 * that migration 036 and the entities agree.
 */
@DataJpaTest
public class TimestampsWithTimeZoneTests {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String columnType(String table, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS"
                        + " WHERE LOWER(TABLE_NAME) = ? AND LOWER(COLUMN_NAME) = ?",
                String.class, table, column);
    }

    @Test
    void the_three_columns_have_a_time_zone_like_the_one_of_game_stats() {
        String gameStats = columnType("gamestats", "create_date");

        assertEquals("TIMESTAMP WITH TIME ZONE", gameStats);
        assertEquals(gameStats, columnType("chat_message", "timestamp"));
        assertEquals(gameStats, columnType("reports", "create_date"));
        assertEquals(gameStats, columnType("report_lines", "create_date"));
    }

    // Each time is set when the row is saved, and is the same moment when it
    // is read again in a new session.
    private void expectSetOnSaveAndKept(Instant saved, Instant before, Instant after, Instant readAgain) {
        assertFalse(saved.isBefore(before.truncatedTo(ChronoUnit.MICROS)), saved + " is before " + before);
        assertTrue(!saved.isAfter(after), saved + " is after " + after);
        assertEquals(saved.truncatedTo(ChronoUnit.MICROS), readAgain);
    }

    @Test
    void a_chat_message_gets_its_time_when_it_is_saved() {
        Instant before = Instant.now();
        ChatMessage message = entityManager.persistFlushFind(
                ChatMessage.builder().userId(1).gameId(2).message("Hello").build());
        Instant after = Instant.now();
        entityManager.clear();

        Instant readAgain = entityManager.find(ChatMessage.class, message.getId()).getTimestamp();

        expectSetOnSaveAndKept(message.getTimestamp(), before, after, readAgain);
    }

    @Test
    void a_report_and_its_lines_get_their_time_when_they_are_saved() {
        Instant before = Instant.now();
        Report report = entityManager.persistFlushFind(Report.builder().gameId(2).name("report")
                .startingDate(LocalDateTime.now())
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear).build());
        ReportLine line = entityManager.persistFlushFind(
                ReportLine.builder().reportId(report.getId()).userId(1).username("player").build());
        Instant after = Instant.now();
        entityManager.clear();

        expectSetOnSaveAndKept(report.getCreateDate(), before, after,
                entityManager.find(Report.class, report.getId()).getCreateDate());
        expectSetOnSaveAndKept(line.getCreateDate(), before, after,
                entityManager.find(ReportLine.class, line.getId()).getCreateDate());
    }
}
