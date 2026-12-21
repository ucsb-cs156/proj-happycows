package edu.ucsb.cs156.happiercows.migrations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.changelog.ChangeSet;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Runs 031_attach_each_consent_briefing_to_one_game.json with Liquibase, on a
 * database that has data from before it (see issue #503). Running only its SQL
 * would not do, because it drops the table and column that it reads from, and
 * has a precondition.
 */
public class AttachEachConsentBriefingToOneGameMigrationTests {

    private static final String CHANGE_SET_ID = "031-attach-each-consent-briefing-to-one-game";
    private static final Contexts ALL_CONTEXTS = new Contexts();
    private static final LabelExpression ALL_LABELS = new LabelExpression();

    private Connection connection;
    private JdbcTemplate jdbc;
    private Liquibase liquibase;

    @BeforeEach
    void migrateToTheVersionBefore() throws Exception {
        connection = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
        liquibase = new Liquibase("db/migration/changelog-master.json", new ClassLoaderResourceAccessor(),
                DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection)));

        int before = 0;
        for (ChangeSet changeSet : liquibase.listUnrunChangeSets(ALL_CONTEXTS, ALL_LABELS)) {
            if (changeSet.getId().equals(CHANGE_SET_ID)) {
                break;
            }
            before++;
        }
        liquibase.update(before, ALL_CONTEXTS, ALL_LABELS);
        jdbc.update("INSERT INTO users (id, email, admin, email_verified, suspended)"
                + " VALUES (1, 'pat@example.org', FALSE, TRUE, FALSE)");
    }

    @AfterEach
    void close() throws Exception {
        connection.close();
    }

    private void insertBriefing(long id, boolean locked) {
        jdbc.update("INSERT INTO consent_briefings (id, owner_id, created_at, beta_test_mode, locked)"
                + " VALUES (?, 1, '2026-01-01 00:00:00', TRUE, ?)", id, locked);
    }

    private void insertGame(long id, Long briefingId) {
        jdbc.update("""
                INSERT INTO game (id, name, consent_briefing_id, last_date, show_leaderboard, show_chat,
                    capacity_per_user, carrying_capacity, cow_price, milk_price, starting_balance, degradation_rate)
                VALUES (?, 'Game', ?, '2026-12-31 00:00:00', FALSE, FALSE, 1, 1, 1, 1, 1, 1)""", id, briefingId);
    }

    private void insertHistory(long gameId, long briefingId, String attached, String detached) {
        jdbc.update("INSERT INTO game_consent_briefings (game_id, consent_briefing_id, attached_at, detached_at)"
                + " VALUES (?, ?, ?, ?)", gameId, briefingId, attached, detached);
    }

    private void insertDecision(long gameId, long briefingId) {
        jdbc.update("INSERT INTO consent_decisions (user_id, game_id, consent_briefing_id, agreed, full_name, decided_at)"
                + " VALUES (1, ?, ?, TRUE, 'Pat', '2026-01-05 00:00:00')", gameId, briefingId);
    }

    private Map<Long, String> gameAndDateByBriefing() {
        Map<Long, String> result = new HashMap<>();
        jdbc.query("SELECT id, game_id, attached_at FROM consent_briefings", rs -> {
            result.put(rs.getLong("id"), rs.getObject("game_id") + " since " + rs.getTimestamp("attached_at"));
        });
        return result;
    }

    @Test
    void a_briefing_belongs_to_the_game_that_has_it_now_or_whose_players_decided_about_it() throws Exception {
        for (long id = 1; id <= 6; id++) {
            insertBriefing(id, id != 5);
        }
        // Game 10 had 1, 2 and 1 again. A player decided about both. It also had 3, which nobody decided about.
        insertGame(10, 1L);
        insertHistory(10, 1, "2026-01-02 00:00:00", "2026-01-03 00:00:00");
        insertHistory(10, 2, "2026-01-03 00:00:00", "2026-01-04 00:00:00");
        insertHistory(10, 3, "2026-01-04 00:00:00", "2026-01-05 00:00:00");
        insertHistory(10, 1, "2026-01-06 00:00:00", null);
        insertDecision(10, 1);
        insertDecision(10, 1);
        insertDecision(10, 2);
        // Game 11 was deleted after a player decided about 4
        insertHistory(11, 4, "2026-01-07 00:00:00", "2026-01-08 00:00:00");
        insertDecision(11, 4);
        // Nobody ever attached 5. Game 12 has 6, but the history doesn't say since when.
        insertGame(12, 6L);
        insertGame(13, null);

        liquibase.update(ALL_CONTEXTS, ALL_LABELS);

        assertEquals(
                Map.of(
                        1L, "10 since 2026-01-06 00:00:00.0",
                        2L, "10 since 2026-01-03 00:00:00.0",
                        3L, "null since null",
                        4L, "11 since 2026-01-07 00:00:00.0",
                        5L, "null since null",
                        6L, "12 since 2026-01-01 00:00:00.0"),
                gameAndDateByBriefing());
    }

    @Test
    void it_stops_if_a_briefing_belongs_to_two_games() {
        insertBriefing(1, true);
        insertGame(10, null);
        insertDecision(10, 1);
        insertGame(11, 1L);

        LiquibaseException e = assertThrows(LiquibaseException.class,
                () -> liquibase.update(ALL_CONTEXTS, ALL_LABELS));

        assertTrue(e.getMessage().contains("A consent briefing belongs to more than one game"), e.getMessage());
    }
}
