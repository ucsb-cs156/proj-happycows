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
 * Runs the SQL of 028_give_games_the_owner_of_their_course.json, read from the
 * file itself, on the schema that Liquibase builds. Liquibase has already
 * applied it by the time a test starts, but to a database with no games. See
 * issue #479.
 */
@DataJpaTest
public class GiveGamesTheOwnerOfTheirCourseMigrationTests {

    private static final String CHANGE_SET_RESOURCE =
            "db/migration/changes/028_give_games_the_owner_of_their_course.json";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String migrationSql() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(CHANGE_SET_RESOURCE)) {
            JsonNode changeSet =
                    new ObjectMapper().readTree(input).at("/databaseChangeLog/0/changeSet");
            return changeSet.at("/changes/0/sql/sql").asText();
        }
    }

    private Long insertUser(String email) {
        jdbcTemplate.update(
                "INSERT INTO users (email, admin, email_verified, suspended) VALUES (?, FALSE, TRUE, FALSE)", email);
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private Long insertCourse(String name, Long ownerId) {
        jdbcTemplate.update("INSERT INTO courses (name, owner_id) VALUES (?, ?)", name, ownerId);
        return jdbcTemplate.queryForObject("SELECT id FROM courses WHERE name = ?", Long.class, name);
    }

    private void insertGame(String name, Long courseId, Long ownerId) {
        jdbcTemplate.update(
                """
                INSERT INTO game (name, course_id, owner_id, last_date, show_leaderboard, show_chat,
                    capacity_per_user, carrying_capacity, cow_price, milk_price, starting_balance, degradation_rate)
                VALUES (?, ?, ?, '2026-12-31 00:00:00', FALSE, FALSE, 1, 1, 1, 1, 1, 1)""",
                name, courseId, ownerId);
    }

    private Map<String, Long> ownersByGame() {
        Map<String, Long> owners = new HashMap<>();
        jdbcTemplate.query(
                "SELECT name, owner_id FROM game",
                rs -> {
                    owners.put(rs.getString("name"), rs.getObject("owner_id", Long.class));
                });
        return owners;
    }

    @Test
    void games_get_the_owner_of_their_course_if_it_has_one() throws Exception {
        Long ada = insertUser("ada@ucsb.edu");
        Long ben = insertUser("ben@ucsb.edu");
        Long cam = insertUser("cam@ucsb.edu");
        Long adasCourse = insertCourse("Ada's", ada);
        Long bensCourse = insertCourse("Ben's", ben);
        Long nobodysCourse = insertCourse("Nobody's", null);

        insertGame("Cam's, in Ada's course", adasCourse, cam);
        insertGame("nobody's, in Ada's course", adasCourse, null);
        insertGame("Ada's, in Ada's course", adasCourse, ada);
        insertGame("Cam's, in Ben's course", bensCourse, cam);
        insertGame("Cam's, in nobody's course", nobodysCourse, cam);
        insertGame("nobody's, in nobody's course", nobodysCourse, null);
        insertGame("Cam's, in no course", null, cam);
        insertGame("Cam's, in a deleted course", -1L, cam);

        Map<String, Long> expected = new HashMap<>();
        expected.put("Cam's, in Ada's course", ada);
        expected.put("nobody's, in Ada's course", ada);
        expected.put("Ada's, in Ada's course", ada);
        expected.put("Cam's, in Ben's course", ben);
        expected.put("Cam's, in nobody's course", cam);
        expected.put("nobody's, in nobody's course", null);
        expected.put("Cam's, in no course", cam);
        expected.put("Cam's, in a deleted course", cam);

        jdbcTemplate.execute(migrationSql());
        assertEquals(expected, ownersByGame());
    }
}
