package edu.ucsb.cs156.happiercows.migrations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Checks the owner columns in the schema that Liquibase actually builds. */
@DataJpaTest
public class AddOwnerToCoursesAndGameMigrationTests {

    private static final String INSERT_COURSE = "INSERT INTO courses (name) VALUES ('Old')";
    private static final String INSERT_GAME = """
            INSERT INTO game (name, last_date, show_leaderboard, show_chat, capacity_per_user, carrying_capacity,
                cow_price, milk_price, starting_balance, degradation_rate)
            VALUES ('Old', '2026-12-31 00:00:00', FALSE, FALSE, 1, 1, 1, 1, 1, 1)""";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long ownerOf(String table) {
        return jdbcTemplate.queryForObject(
                "SELECT owner_id FROM " + table + " WHERE name = 'Old'", Long.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {INSERT_COURSE, INSERT_GAME})
    void there_is_no_owner_until_one_is_chosen_and_it_must_be_a_user(String insert) {
        String table = insert.split(" ")[2];
        // a row that does not mention the new column, like the ones from before the upgrade
        jdbcTemplate.update(insert);
        assertNull(ownerOf(table));

        jdbcTemplate.update(
                "INSERT INTO users (email, admin, email_verified, suspended) VALUES ('owner@ucsb.edu', FALSE, TRUE, FALSE)");
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = 'owner@ucsb.edu'", Long.class);
        jdbcTemplate.update("UPDATE " + table + " SET owner_id = ?", userId);
        assertEquals(userId, ownerOf(table));

        // the course or game stays when its owner's account is deleted
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        assertNull(ownerOf(table));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("UPDATE " + table + " SET owner_id = -1"));
    }
}
