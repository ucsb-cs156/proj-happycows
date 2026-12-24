package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ucsb.cs156.happiercows.entities.ParticipantNumber;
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
 * Keeps the participant numbers of the research data (see issue #515) in the
 * tables that Liquibase builds.
 */
@DataJpaTest
public class ParticipantNumberRepositoryTests {
    private static final Instant NOW = Instant.parse("2026-12-18T18:00:00Z");

    @Autowired
    ParticipantNumberRepository repository;

    @Autowired
    ResearchDataFileRepository researchDataFileRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    private long chris;
    private long pat;

    @BeforeEach
    void setUp() {
        chris = userRepository.save(User.builder().email("cgaucho@ucsb.edu").build()).getId();
        pat = userRepository.save(User.builder().email("pat@ucsb.edu").build()).getId();
    }

    private ParticipantNumber give(long gameId, long userId, int number) {
        ParticipantNumber saved = repository.save(ParticipantNumber.builder()
                .gameId(gameId).userId(userId).participantNumber(number).assignedAt(NOW).build());
        entityManager.flush();
        return saved;
    }

    @Test
    void lists_the_numbers_of_one_game() {
        ParticipantNumber first = give(1, chris, 345);
        give(2, chris, 345);
        ParticipantNumber second = give(1, pat, 100);
        entityManager.clear();

        List<ParticipantNumber> numbers = repository.findAllByGameId(1);

        assertEquals(List.of(first, second), numbers);
    }

    @Test
    void a_number_is_never_changed_and_the_repository_can_only_add_and_list_them() {
        ParticipantNumber number = give(1, chris, 345);

        number.setParticipantNumber(999);
        repository.save(number);
        entityManager.flush();
        entityManager.clear();

        assertEquals(345, repository.findAllByGameId(1).get(0).getParticipantNumber());
        List<String> methods = Arrays.stream(ParticipantNumberRepository.class.getDeclaredMethods())
                .map(Method::getName).sorted().toList();
        assertEquals(List.of("findAllByGameId", "save"), methods);
    }

    @Test
    void a_player_has_one_number_in_a_game() {
        give(1, chris, 345);

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO participant_numbers (game_id, user_id, participant_number, assigned_at)"
                        + " VALUES (1, ?, 346, CURRENT_TIMESTAMP)", chris));
    }

    @Test
    void two_players_never_have_the_same_number_in_a_game() {
        give(1, chris, 345);

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO participant_numbers (game_id, user_id, participant_number, assigned_at)"
                        + " VALUES (1, ?, 345, CURRENT_TIMESTAMP)", pat));
    }

    @Test
    void a_number_belongs_to_a_user_but_its_game_may_be_gone() {
        give(999_999, chris, 345);

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO participant_numbers (game_id, user_id, participant_number, assigned_at)"
                        + " VALUES (1, -1, 345, CURRENT_TIMESTAMP)"));
    }

    @Test
    void a_record_of_a_file_is_not_a_list_of_names_unless_it_says_so() {
        jdbc.update("INSERT INTO research_data_files (game_id, made_by_user_id, made_for, made_at, test_data)"
                + " VALUES (1, ?, 'Research team', CURRENT_TIMESTAMP, FALSE)", chris);
        researchDataFileRepository.save(ResearchDataFile.builder()
                .gameId(1).madeByUserId(chris).madeFor("Homework linker").madeAt(NOW).namesList(true).build());
        entityManager.flush();
        entityManager.clear();

        List<ResearchDataFile> files = researchDataFileRepository.findAllByGameIdOrderByIdDesc(1);

        assertEquals(List.of("Homework linker", "Research team"), files.stream().map(ResearchDataFile::getMadeFor).toList());
        assertTrue(files.get(0).isNamesList());
        assertFalse(files.get(1).isNamesList());
    }
}
