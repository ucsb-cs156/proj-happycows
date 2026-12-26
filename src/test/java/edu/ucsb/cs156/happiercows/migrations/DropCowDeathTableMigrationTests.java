package edu.ucsb.cs156.happiercows.migrations;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Migration 035 drops the table cowdeath, which the app never used (see issue
 * #536). The database here is built by all the Liquibase migrations.
 */
@DataJpaTest
public class DropCowDeathTableMigrationTests {

    private static final String CHANGE_SET_RESOURCE = "db/migration/changes/035_drop_cowdeath_table.json";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private int count(String sql, Object... args) {
        return jdbcTemplate.queryForObject(sql, Integer.class, args);
    }

    @Test
    void the_table_is_gone_and_the_count_of_cow_deaths_stays() {
        assertEquals(0, count("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = ?",
                "cowdeath"));
        assertEquals(1, count("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS"
                + " WHERE LOWER(TABLE_NAME) = 'farmer' AND LOWER(COLUMN_NAME) = ?", "cow_deaths"));
    }

    // A database that no longer has the table marks the change set as run,
    // instead of failing.
    @Test
    void the_change_set_runs_only_where_the_table_exists() throws Exception {
        JsonNode changeSet;
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(CHANGE_SET_RESOURCE)) {
            changeSet = new ObjectMapper().readTree(input).get("databaseChangeLog").get(0).get("changeSet");
        }
        JsonNode preConditions = changeSet.get("preConditions");

        assertEquals("MARK_RAN", preConditions.get(0).get("onFail").asText());
        assertEquals("cowdeath", preConditions.get(1).get("tableExists").get("tableName").asText());
        assertEquals("cowdeath", changeSet.get("changes").get(0).get("dropTable").get("tableName").asText());
    }
}
