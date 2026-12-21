package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.documents.DocumentFormat;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingRefusedException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.models.ConsentBriefingContent;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/consent-briefings")
@PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
public class ConsentBriefingController extends ApiController {
    private static final int MAX_REFERENCE_LENGTH = 255;

    private final ConsentBriefingRepository repository;
    private final ConsentBriefingFileService fileService;

    public ConsentBriefingController(ConsentBriefingRepository repository, ConsentBriefingFileService fileService) {
        this.repository = repository;
        this.fileService = fileService;
    }

    private boolean isAdmin() {
        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(role -> role.getAuthority().equals("ROLE_ADMIN"));
    }

    private ConsentBriefing accessible(ConsentBriefing briefing) {
        if (!isAdmin() && briefing.getOwnerId() != getCurrentUser().getUser().getId()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return briefing;
    }

    private ConsentBriefing forUpdate(long id) {
        return accessible(repository.findForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException(ConsentBriefing.class, id)));
    }

    private void requireUnlocked(ConsentBriefing briefing) {
        if (briefing.isLocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Briefing is locked");
        }
    }

    private void requireContent(ConsentBriefingContent content) {
        if (content == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Briefing content is required");
        }
    }

    @GetMapping
    public Iterable<ConsentBriefing> list(
            @Parameter(name = "ownOnly", description = "only the briefings that the current user owns, for an admin too")
            @RequestParam(defaultValue = "false") boolean ownOnly) {
        return isAdmin() && !ownOnly
                ? repository.findAll()
                : repository.findByOwnerId(getCurrentUser().getUser().getId());
    }

    @GetMapping("/{id}")
    public ConsentBriefing get(@PathVariable long id) {
        return accessible(repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(ConsentBriefing.class, id)));
    }

    @Operation(summary = "Download a briefing as a file, to submit it to the Human Subjects Committee")
    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> download(@PathVariable long id, @RequestParam DocumentFormat format)
            throws IOException {
        return fileService.forCommittee(get(id), format);
    }

    @PostMapping
    public ConsentBriefing create(@RequestBody ConsentBriefingContent content) {
        requireContent(content);
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(getCurrentUser().getUser().getId());
        briefing.setContent(content);
        return repository.save(briefing);
    }

    @PutMapping("/{id}")
    @Transactional
    public ConsentBriefing update(@PathVariable long id, @RequestBody ConsentBriefingContent content) {
        requireContent(content);
        ConsentBriefing briefing = forUpdate(id);
        requireUnlocked(briefing);
        briefing.setContent(content);
        briefing.setBetaTestMode(true);
        briefing.setProtocolReference(null);
        return repository.save(briefing);
    }

    /**
     * A copy with the same title and text. So a copy of an approved briefing is
     * approved too (#505), until somebody edits it; see {@link #update}.
     */
    @PostMapping("/{id}/clone")
    public ConsentBriefing cloneBriefing(@PathVariable long id) {
        ConsentBriefing original = get(id);
        ConsentBriefing copy = new ConsentBriefing();
        copy.setOwnerId(getCurrentUser().getUser().getId());
        copy.setClonedFromId(original.getId());
        copy.setContent(original.getContent());
        copy.setBetaTestMode(original.isBetaTestMode());
        copy.setProtocolReference(original.getProtocolReference());
        return repository.save(copy);
    }

    @Operation(summary = "Approve a briefing, or correct the reference of an approved one",
            description = "Do this only after the Human Subjects Committee approved exactly this text")
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ConsentBriefing approve(@PathVariable long id, @RequestBody Map<String, String> request) {
        ConsentBriefing briefing = forUpdate(id);
        // Players who answered a test were told that their data won't be used
        // for research. Correcting the reference doesn't change what they read.
        if (briefing.isLocked() && briefing.isBetaTestMode()) {
            throw new ConsentBriefingRefusedException(
                    "Consent briefing %d is in a game as a test, so it cannot be approved now.".formatted(id)
                            + " Take it off the game first, or duplicate it, and approve the copy.");
        }
        if (briefing.getContent() == null || !briefing.getContent().isComplete()) {
            throw new ConsentBriefingRefusedException(
                    "Consent briefing %d is not complete, so it cannot be approved.".formatted(id));
        }
        briefing.setProtocolReference(checkReference(request.get("protocolReference")));
        briefing.setBetaTestMode(false);
        return repository.save(briefing);
    }

    private static String checkReference(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new ConsentBriefingRefusedException("Enter the protocol number or exemption reference.");
        }
        if (reference.strip().length() > MAX_REFERENCE_LENGTH) {
            throw new ConsentBriefingRefusedException(
                    "The reference can have at most %d characters.".formatted(MAX_REFERENCE_LENGTH));
        }
        return reference.strip();
    }

    @Operation(summary = "Take the approval away from a briefing that is not in a game")
    @DeleteMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ConsentBriefing withdrawApproval(@PathVariable long id) {
        ConsentBriefing briefing = forUpdate(id);
        if (briefing.isLocked()) {
            throw new ConsentBriefingRefusedException(
                    "Consent briefing %d is in a game, so its approval cannot be taken away.".formatted(id)
                            + " The game can stop asking players instead.");
        }
        briefing.setProtocolReference(null);
        briefing.setBetaTestMode(true);
        return repository.save(briefing);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Object delete(@PathVariable long id) {
        ConsentBriefing briefing = forUpdate(id);
        requireUnlocked(briefing);
        repository.delete(briefing);
        return genericMessage("Consent briefing with id %s deleted".formatted(id));
    }
}
