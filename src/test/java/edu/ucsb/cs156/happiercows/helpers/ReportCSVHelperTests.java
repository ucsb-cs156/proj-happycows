package edu.ucsb.cs156.happiercows.helpers;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import edu.ucsb.cs156.happiercows.entities.ReportLine;

public class ReportCSVHelperTests {

    @Test
    void private_constructor_is_inaccessible_by_default_but_instantiateable_via_reflection_for_coverage()
            throws Exception {
        Constructor<ReportCSVHelper> constructor = ReportCSVHelper.class.getDeclaredConstructor();

        assertTrue(Modifier.isPrivate(constructor.getModifiers()));

        constructor.setAccessible(true);

        assertDoesNotThrow(() -> constructor.newInstance());
    }

    private static String lastColumn(ReportLine line) throws Exception {
        String csv = new String(ReportCSVHelper.toCSV(List.of(line)).readAllBytes(), StandardCharsets.UTF_8);
        String row = csv.split("\r\n")[1];
        return row.substring(row.lastIndexOf(',') + 1);
    }

    // The report date is in Pacific time, in the same format as the game stats
    // CSV, whatever the server's own time zone is (see issue #325).
    @Test
    void the_report_date_is_in_pacific_time_in_summer_and_in_winter() throws Exception {
        assertEquals("2001-09-08 18:46:40",
                lastColumn(ReportLine.builder().createDate(Instant.parse("2001-09-09T01:46:40Z")).build()));
        assertEquals("2026-01-15 12:00:00",
                lastColumn(ReportLine.builder().createDate(Instant.parse("2026-01-15T20:00:00Z")).build()));
    }

    @Test
    void a_line_without_a_date_has_an_empty_report_date() throws Exception {
        String csv = new String(ReportCSVHelper.toCSV(List.of(ReportLine.builder().build())).readAllBytes(),
                StandardCharsets.UTF_8);

        assertTrue(csv.endsWith(",0,0,\r\n"), csv);
    }
}
