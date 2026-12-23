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
 * Runs the SQL of 032_give_briefings_the_owner_of_their_game.json, read from the
 * file itself, on the schema that Liquibase builds. Liquibase has already
 * applied it by the time a test starts, but to a database with no games. See
 * issue #504.
 */
@DataJpaTest
public class GiveBriefingsTheOwnerOfTheirGameMigrationTests {

    private static final String CHANGE_SET_RESOURCE =
            "db/migration/changes/032_give_briefings_the_owner_of_their_game.json";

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

    private Long insertGame(String name, Long ownerId) {
        jdbcTemplate.update(
                """
                INSERT INTO game (name, owner_id, last_date, show_leaderboard, show_chat,
                    capacity_per_user, carrying_capacity, cow_price, milk_price, starting_balance, degradation_rate)
                VALUES (?, ?, '2026-12-31 00:00:00', FALSE, FALSE, 1, 1, 1, 1, 1, 1)""",
                name, ownerId);
        return jdbcTemplate.queryForObject("SELECT id FROM game WHERE name = ?", Long.class, name);
    }

    private void insertBriefing(String title, Long gameId, Long ownerId) {
        jdbcTemplate.update(
                "INSERT INTO consent_briefings (title, game_id, owner_id, created_at, beta_test_mode) VALUES (?, ?, ?, CURRENT_TIMESTAMP, TRUE)",
                title, gameId, ownerId);
    }

    private Map<String, Long> ownersByBriefing() {
        Map<String, Long> owners = new HashMap<>();
        jdbcTemplate.query(
                "SELECT title, owner_id FROM consent_briefings",
                rs -> {
                    owners.put(rs.getString("title"), rs.getObject("owner_id", Long.class));
                });
        return owners;
    }

    @Test
    void briefings_get_the_owner_of_their_game_if_it_has_one() throws Exception {
        Long ada = insertUser("ada@ucsb.edu");
        Long cam = insertUser("cam@ucsb.edu");
        Long adasGame = insertGame("Ada's", ada);
        Long nobodysGame = insertGame("Nobody's", null);

        insertBriefing("Cam's, in Ada's game", adasGame, cam);
        insertBriefing("Ada's, in Ada's game", adasGame, ada);
        insertBriefing("Cam's, in nobody's game", nobodysGame, cam);
        insertBriefing("Cam's, in no game", null, cam);
        insertBriefing("Cam's, in a deleted game", -1L, cam);

        Map<String, Long> expected = new HashMap<>();
        expected.put("Cam's, in Ada's game", ada);
        expected.put("Ada's, in Ada's game", ada);
        expected.put("Cam's, in nobody's game", cam);
        expected.put("Cam's, in no game", cam);
        expected.put("Cam's, in a deleted game", cam);

        jdbcTemplate.execute(migrationSql());
        assertEquals(expected, ownersByBriefing());
    }
}
