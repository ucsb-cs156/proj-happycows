package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ConsentBriefingService {
    private final ConsentBriefingRepository repository;

    public ConsentBriefingService(ConsentBriefingRepository repository) {
        this.repository = repository;
    }

    /**
     * Call within the transaction that records the game attachment, so the row
     * lock and the permanent briefing lock are committed with the attachment.
     */
    @Transactional
    public ConsentBriefing lockForAttachment(long id, long userId, boolean admin) {
        ConsentBriefing briefing = repository.findForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException(ConsentBriefing.class, id));
        if (!admin && briefing.getOwnerId() != userId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (briefing.getContent() == null || !briefing.getContent().isComplete()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Briefing is incomplete");
        }
        briefing.setLocked(true);
        return repository.save(briefing);
    }
}
