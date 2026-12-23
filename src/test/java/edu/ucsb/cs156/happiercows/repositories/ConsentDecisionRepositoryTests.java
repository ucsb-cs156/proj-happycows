package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.ConsentDecision;
import edu.ucsb.cs156.happiercows.entities.User;
import jakarta.persistence.EntityManager;

/**
 * Runs the queries of ConsentDecisionRepository on the table that Liquibase
 * builds (see issue #443).
 */
@DataJpaTest
public class ConsentDecisionRepositoryTests {
    @Autowired
    ConsentDecisionRepository repository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ConsentBriefingRepository briefingRepository;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    private long pat;
    private long sam;
    private long briefing;
    private long otherBriefing;

    @BeforeEach
    void setUp() {
        pat = userRepository.save(User.builder().email("pat@example.org").build()).getId();
        sam = userRepository.save(User.builder().email("sam@example.org").build()).getId();
        briefing = saveBriefing();
        otherBriefing = saveBriefing();
    }

    private long saveBriefing() {
        ConsentBriefing consentBriefing = new ConsentBriefing();
        consentBriefing.setOwnerId(sam);
        return briefingRepository.save(consentBriefing).getId();
    }

    private ConsentDecision decide(long userId, long gameId, long briefingId, boolean agreed) {
        ConsentDecision saved = repository.save(ConsentDecision.builder()
                .userId(userId).gameId(gameId).consentBriefingId(briefingId).agreed(agreed)
                .fullName("Signed").decidedAt(Instant.now()).build());
        entityManager.flush();
        return saved;
    }

    @Test
    void a_players_decisions_come_newest_first_and_nobody_elses_come_with_them() {
        ConsentDecision first = decide(pat, 1, briefing, true);
        decide(sam, 1, briefing, true);
        ConsentDecision second = decide(pat, 2, briefing, false);
        ConsentDecision third = decide(pat, 1, briefing, false);
        entityManager.clear();

        List<Long> ids = repository.findAllByUserIdOrderByIdDesc(pat).stream().map(ConsentDecision::getId).toList();
        assertEquals(List.of(third.getId(), second.getId(), first.getId()), ids);
    }

    @Test
    void it_knows_whether_a_player_decided_about_a_briefing_in_a_game() {
        decide(pat, 1, briefing, false);

        assertTrue(repository.existsByUserIdAndGameIdAndConsentBriefingId(pat, 1, briefing));
        assertFalse(repository.existsByUserIdAndGameIdAndConsentBriefingId(pat, 1, otherBriefing));
        assertFalse(repository.existsByUserIdAndGameIdAndConsentBriefingId(pat, 2, briefing));
        assertFalse(repository.existsByUserIdAndGameIdAndConsentBriefingId(sam, 1, briefing));
    }

    @Test
    void it_knows_whether_anybody_decided_about_a_briefing() {
        decide(pat, 1, briefing, false);

        assertTrue(repository.existsByConsentBriefingId(briefing));
        assertFalse(repository.existsByConsentBriefingId(otherBriefing));
    }

    @Test
    void a_decision_is_never_changed() {
        ConsentDecision decision = decide(pat, 1, briefing, true);

        decision.setAgreed(false);
        decision.setFullName("Changed");
        repository.save(decision);
        entityManager.flush();
        entityManager.clear();

        ConsentDecision saved = repository.findAllByUserIdOrderByIdDesc(pat).get(0);
        assertTrue(saved.isAgreed());
        assertEquals("Signed", saved.getFullName());
    }

    @Test
    void all_decisions_about_a_game_come_newest_first_for_research_data() {
        ConsentDecision first = decide(pat, 1, briefing, true);
        decide(pat, 2, briefing, true);
        ConsentDecision second = decide(sam, 1, otherBriefing, false);
        ConsentDecision third = decide(pat, 1, briefing, false);
        entityManager.clear();

        List<Long> ids = repository.findAllByGameIdOrderByIdDesc(1).stream().map(ConsentDecision::getId).toList();
        assertEquals(List.of(third.getId(), second.getId(), first.getId()), ids);
    }

    @Test
    void the_repository_can_only_add_decisions_and_find_a_players_own_or_a_games_for_research_or_whether_there_are_any() {
        List<String> methods = Arrays.stream(ConsentDecisionRepository.class.getDeclaredMethods())
                .map(Method::getName).sorted().toList();
        assertEquals(List.of("existsByConsentBriefingId", "existsByUserIdAndGameIdAndConsentBriefingId",
                        "findAllByGameIdOrderByIdDesc", "findAllByUserIdOrderByIdDesc", "save"),
                methods);
    }

    @Test
    void a_decision_must_be_by_a_user_about_a_briefing_but_its_game_may_be_gone() {
        decide(pat, 999_999, briefing, true);

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO consent_decisions (user_id, game_id, consent_briefing_id, agreed, full_name, decided_at)"
                        + " VALUES (-1, 1, ?, TRUE, 'Signed', CURRENT_TIMESTAMP)", briefing));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO consent_decisions (user_id, game_id, consent_briefing_id, agreed, full_name, decided_at)"
                        + " VALUES (?, 1, -1, TRUE, 'Signed', CURRENT_TIMESTAMP)", pat));
    }
}
