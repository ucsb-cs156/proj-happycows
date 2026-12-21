package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.ucsb.cs156.happiercows.entities.ChatMessage;
import edu.ucsb.cs156.happiercows.entities.ResearchDataFile;
import edu.ucsb.cs156.happiercows.entities.User;
import jakarta.persistence.EntityManager;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Runs the queries for research data (see issue #447) on the tables that
 * Liquibase builds.
 */
@DataJpaTest
public class ResearchDataFileRepositoryTests {
    @Autowired
    ResearchDataFileRepository repository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ChatMessageRepository chatMessageRepository;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    private long admin;

    @BeforeEach
    void setUp() {
        admin = userRepository.save(User.builder().email("admin@ucsb.edu").build()).getId();
    }

    private ResearchDataFile record(long gameId, String madeFor) {
        ResearchDataFile saved = repository.save(ResearchDataFile.builder()
                .gameId(gameId).madeByUserId(admin).madeFor(madeFor)
                .madeAt(Instant.parse("2026-12-18T18:00:00Z")).testData(true).build());
        entityManager.flush();
        return saved;
    }

    @Test
    void the_files_of_a_game_come_newest_first() {
        ResearchDataFile first = record(1, "First team");
        record(2, "Another game's team");
        ResearchDataFile second = record(1, "Second team");
        entityManager.clear();

        List<ResearchDataFile> files = repository.findAllByGameIdOrderByIdDesc(1);

        assertEquals(List.of(second.getId(), first.getId()), files.stream().map(ResearchDataFile::getId).toList());
        assertEquals(second, files.get(0));
    }

    @Test
    void a_record_is_never_changed_and_the_repository_can_only_add_and_list_them() {
        ResearchDataFile file = record(1, "Research team");

        file.setMadeFor("Changed");
        repository.save(file);
        entityManager.flush();
        entityManager.clear();

        assertEquals("Research team", repository.findAllByGameIdOrderByIdDesc(1).get(0).getMadeFor());
        List<String> methods = Arrays.stream(ResearchDataFileRepository.class.getDeclaredMethods())
                .map(Method::getName).sorted().toList();
        assertEquals(List.of("findAllByGameIdOrderByIdDesc", "save"), methods);
    }

    @Test
    void a_record_must_be_made_by_a_user_but_its_game_may_be_gone() {
        record(999_999, "Research team");

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO research_data_files (game_id, made_by_user_id, made_for, made_at, test_data)"
                        + " VALUES (1, -1, 'Research team', CURRENT_TIMESTAMP, FALSE)"));
    }

    @Test
    void counts_the_chat_messages_that_a_player_wrote_in_a_game() {
        long other = userRepository.save(User.builder().email("pat@ucsb.edu").build()).getId();
        chatMessageRepository.save(ChatMessage.builder().gameId(1).userId(admin).message("Hello").build());
        chatMessageRepository.save(ChatMessage.builder().gameId(1).userId(admin).message("Hidden").hidden(true).build());
        chatMessageRepository.save(ChatMessage.builder().gameId(1).userId(other).message("Hi").build());
        chatMessageRepository.save(ChatMessage.builder().gameId(2).userId(admin).message("Elsewhere").build());

        assertEquals(2, chatMessageRepository.countByGameIdAndUserId(1, admin));
        assertEquals(0, chatMessageRepository.countByGameIdAndUserId(3, admin));
    }
}
