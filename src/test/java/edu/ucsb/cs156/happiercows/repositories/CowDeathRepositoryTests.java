package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import edu.ucsb.cs156.happiercows.entities.CowDeath;

/**
 * Runs against a database built by the Liquibase migrations, so it checks that
 * migration 034 dropped the unused column zoned_date_time (see issue #324) and
 * that the entity still matches the table.
 */
@DataJpaTest
public class CowDeathRepositoryTests {

    @Autowired
    private CowDeathRepository cowDeathRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private int columns(String name) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS"
                        + " WHERE LOWER(TABLE_NAME) = 'cowdeath' AND LOWER(COLUMN_NAME) = ?",
                Integer.class, name);
    }

    @Test
    void the_unused_zoned_date_time_column_is_gone() {
        assertEquals(1, columns("cows_killed"));
        assertEquals(0, columns("zoned_date_time"));
    }

    @Test
    void a_cow_death_can_be_saved_and_read_back() {
        CowDeath saved = cowDeathRepository.save(
                CowDeath.builder().gameId(2).userId(3).cowsKilled(4).avgHealth(12.5).build());

        CowDeath found = cowDeathRepository.findById(saved.getId()).orElseThrow();

        assertEquals(2, found.getGameId());
        assertEquals(3, found.getUserId());
        assertEquals(4, found.getCowsKilled());
        assertEquals(12.5, found.getAvgHealth());
    }
}
