package edu.ucsb.cs156.happiercows.controllers;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.ucsb.cs156.happiercows.documents.DocumentFormat;
import edu.ucsb.cs156.happiercows.models.ConsentDecisionParams;
import edu.ucsb.cs156.happiercows.models.MyConsentDecision;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingFileService;
import edu.ucsb.cs156.happiercows.services.ConsentDecisionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * A player's decisions about the use of their data for research (see issue
 * #443). Each player can record and see only their own. No other endpoint
 * returns decisions: the briefing promises players that the instructor and
 * the course staff never see them.
 */
@Tag(name = "Consent decisions (each player's own)")
@RequestMapping("/api/consent-decisions")
@RestController
public class ConsentDecisionController extends ApiController {
    @Autowired
    ConsentDecisionService consentDecisionService;

    @Autowired
    ConsentBriefingFileService consentBriefingFileService;

    @Operation(summary = "Record the current user's decision about the use of their data in a game for research."
            + " Yes must be for the game's briefing now. No can also be for a briefing that they decided about before.")
    @PreAuthorize("hasRole('ROLE_USER')")
    @PostMapping("")
    public MyConsentDecision recordDecision(
            @Parameter(name = "decision") @RequestBody ConsentDecisionParams params) {
        return consentDecisionService.record(getCurrentUser().getUser(), params);
    }

    @Operation(summary = "Get the current user's own decisions, newest first, each with the full text of its briefing")
    @PreAuthorize("hasRole('ROLE_USER')")
    @GetMapping("/mine")
    public List<MyConsentDecision> myDecisions() {
        return consentDecisionService.findMine(getCurrentUser().getUser());
    }

    @Operation(summary = "Download the briefing that a game asks the current user about,"
            + " or one that they decided about, as a file to keep")
    @PreAuthorize("hasRole('ROLE_USER')")
    @GetMapping("/briefing-file")
    public ResponseEntity<byte[]> downloadBriefing(
            @Parameter(name = "gameId") @RequestParam long gameId,
            @Parameter(name = "consentBriefingId") @RequestParam long consentBriefingId,
            @Parameter(name = "format") @RequestParam DocumentFormat format) throws IOException {
        return consentBriefingFileService.forPlayer(
                consentDecisionService.findBriefing(getCurrentUser().getUser(), gameId, consentBriefingId), format);
    }
}
