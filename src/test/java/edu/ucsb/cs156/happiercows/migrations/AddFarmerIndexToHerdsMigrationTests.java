package edu.ucsb.cs156.happiercows.migrations;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/** Checks the index in the schema that Liquibase actually builds. */
@DataJpaTest
public class AddFarmerIndexToHerdsMigrationTests {

    @Autowired
    private DataSource dataSource;

    @Test
    void herds_are_indexed_by_the_farmer_who_owns_them() throws Exception {
        List<String> indexedColumns = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
                ResultSet rs = conn.getMetaData().getIndexInfo(null, null, "HERDS", false, false)) {
            while (rs.next()) {
                if ("IDX_HERDS_FARMER".equalsIgnoreCase(rs.getString("INDEX_NAME"))) {
                    indexedColumns.add(rs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
                }
            }
        }

        assertEquals(List.of("game_id", "user_id"), indexedColumns);
    }
}
