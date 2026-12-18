package edu.ucsb.cs156.happiercows.repositories;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
public class ConsentBriefingRepositoryTests {
    @Autowired
    ConsentBriefingRepository repository;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    EntityManager entityManager;

    @Test
    void briefingRoundTripsThroughMigratedSchema() {
        jdbc.update("INSERT INTO users (email, admin, email_verified, suspended) VALUES ('owner@example.org', FALSE, TRUE, FALSE)");
        long ownerId = jdbc.queryForObject("SELECT id FROM users WHERE email = 'owner@example.org'", Long.class);
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(ownerId);
        briefing.getContent().setTitle("Study");
        briefing.getContent().getElement1().setText("Research details");
        briefing.getContent().getElement4().setNotApplicable(true);
        briefing.setClonedFromId(42L);
        long id = repository.save(briefing).getId();
        entityManager.flush();
        entityManager.clear();

        ConsentBriefing saved = repository.findForUpdate(id).orElseThrow();
        assertEquals(ownerId, saved.getOwnerId());
        assertEquals("Study", saved.getContent().getTitle());
        assertEquals("Research details", saved.getContent().getElement1().getText());
        assertTrue(saved.getContent().getElement4().isNotApplicable());
        assertTrue(saved.isBetaTestMode());
        assertFalse(saved.isLocked());
        assertNotNull(saved.getCreatedAt());
        assertEquals(42L, saved.getClonedFromId());
        assertEquals(1, repository.findByOwnerId(ownerId).size());
    }
}
