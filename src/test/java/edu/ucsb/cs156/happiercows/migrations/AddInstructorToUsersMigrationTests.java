package edu.ucsb.cs156.happiercows.migrations;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Checks the default in the schema that Liquibase actually builds. */
@DataJpaTest
public class AddInstructorToUsersMigrationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void users_are_not_instructors_unless_they_are_made_one() {
        // a row that does not mention the new column, like the ones from before the upgrade
        jdbcTemplate.update(
                "INSERT INTO users (email, admin, email_verified, suspended) VALUES ('old@ucsb.edu', TRUE, TRUE, FALSE)");

        assertEquals(
                false,
                jdbcTemplate.queryForObject(
                        "SELECT instructor FROM users WHERE email = 'old@ucsb.edu'", Boolean.class));
    }
}
