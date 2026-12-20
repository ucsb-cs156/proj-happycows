package edu.ucsb.cs156.happiercows.migrations;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Runs the SQL of 027_clear_course_zero_from_games.json, read from the file
 * itself, on the schema that Liquibase builds. Liquibase has already applied
 * it by the time a test starts, but to a database with no games. See issue
 * #480.
 */
@DataJpaTest
public class ClearCourseZeroFromGamesMigrationTests {

    private static final String CHANGE_SET_RESOURCE =
            "db/migration/changes/027_clear_course_zero_from_games.json";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String migrationSql() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(CHANGE_SET_RESOURCE)) {
            JsonNode changeSet =
                    new ObjectMapper().readTree(input).at("/databaseChangeLog/0/changeSet");
            return changeSet.at("/changes/0/sql/sql").asText();
        }
    }

    private void insertGame(String name, Long courseId) {
        jdbcTemplate.update(
                """
                INSERT INTO game (name, course_id, last_date, show_leaderboard, show_chat, capacity_per_user,
                    carrying_capacity, cow_price, milk_price, starting_balance, degradation_rate)
                VALUES (?, ?, '2026-12-31 00:00:00', FALSE, FALSE, 1, 1, 1, 1, 1, 1)""",
                name, courseId);
    }

    private Map<String, Long> courseIdsByGame() {
        Map<String, Long> courseIds = new HashMap<>();
        jdbcTemplate.query(
                "SELECT name, course_id FROM game",
                rs -> {
                    courseIds.put(rs.getString("name"), rs.getObject("course_id", Long.class));
                });
        return courseIds;
    }

    @Test
    void only_games_in_course_zero_are_changed() throws Exception {
        insertGame("edited, so in course 0", 0L);
        insertGame("in no course", null);
        insertGame("in a real course", 1L);

        Map<String, Long> expected = new HashMap<>();
        expected.put("edited, so in course 0", null);
        expected.put("in no course", null);
        expected.put("in a real course", 1L);

        jdbcTemplate.execute(migrationSql());
        assertEquals(expected, courseIdsByGame());
    }
}
