package edu.ucsb.cs156.happiercows.migrations;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class AddLastHerdNumberToFarmerMigrationTests {

    private static final String CHANGE_SET_RESOURCE =
            "db/migration/changes/021_add_last_herd_number_to_farmer.json";

    private JsonNode changes() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        try (InputStream input =
                getClass().getClassLoader().getResourceAsStream(CHANGE_SET_RESOURCE)) {
            return mapper.readTree(input).get("databaseChangeLog").get(0)
                    .get("changeSet").get("changes");
        }
    }

    @Test
    void each_existing_farmer_continues_from_their_highest_current_herd_number() throws Exception {
        JsonNode changes = changes();
        JsonNode column = changes.get(0).get("addColumn").get("columns").get(0).get("column");
        assertEquals("farmer", changes.get(0).get("addColumn").get("tableName").asText());
        assertEquals("last_herd_number", column.get("name").asText());
        assertEquals("INT", column.get("type").asText());
        assertEquals(0, column.get("defaultValueNumeric").asInt());
        String backfillSql = changes.get(1).get("sql").get("sql").asText();

        try (Connection conn = DriverManager.getConnection(
                "jdbc:h2:mem:migration021test_" + System.identityHashCode(this))) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE farmer (user_id BIGINT NOT NULL, game_id BIGINT NOT NULL, "
                        + "PRIMARY KEY (user_id, game_id))");
                stmt.execute("CREATE TABLE herds (id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                        + "user_id BIGINT NOT NULL, game_id BIGINT NOT NULL, "
                        + "num_cows INT NOT NULL, health DOUBLE PRECISION NOT NULL, "
                        + "herd_number INT DEFAULT 0 NOT NULL)");

                stmt.execute("INSERT INTO farmer (user_id, game_id) VALUES (1, 1), (2, 1), (1, 2), (3, 1)");
                // user 1 in game 1 has herds #1 and #4 (#2 and #3 are gone);
                // user 2 in game 1 has herd #2; user 1 in game 2 has herd #7;
                // user 3 in game 1 has no herds.
                stmt.execute("INSERT INTO herds (user_id, game_id, num_cows, health, herd_number) VALUES "
                        + "(1, 1, 5, 100.0, 1), (2, 1, 3, 90.0, 2), (1, 2, 4, 80.0, 7), (1, 1, 2, 70.0, 4)");

                stmt.execute("ALTER TABLE farmer ADD last_herd_number INT DEFAULT 0 NOT NULL");
                stmt.execute(backfillSql);

                Map<String, Integer> expected = new LinkedHashMap<>();
                expected.put("user 1 game 1", 4);
                expected.put("user 1 game 2", 7);
                expected.put("user 2 game 1", 2);
                expected.put("user 3 game 1", 0);

                assertEquals(expected, lastHerdNumbers(stmt));
            }
        }
    }

    private Map<String, Integer> lastHerdNumbers(Statement stmt) throws Exception {
        Map<String, Integer> actual = new LinkedHashMap<>();
        try (ResultSet rs = stmt.executeQuery(
                "SELECT user_id, game_id, last_herd_number FROM farmer ORDER BY user_id, game_id")) {
            while (rs.next()) {
                actual.put("user " + rs.getLong("user_id") + " game " + rs.getLong("game_id"),
                        rs.getInt("last_herd_number"));
            }
        }
        return actual;
    }
}
