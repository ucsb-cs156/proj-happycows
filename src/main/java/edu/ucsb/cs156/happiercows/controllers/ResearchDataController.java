package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.models.ResearchDataFileInfo;
import edu.ucsb.cs156.happiercows.services.ResearchDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Files of research data, which admins give to researchers (see issue #447),
 * and the list of the names and participant numbers in them (#515). Only
 * admins: instructors are refused, for their own games too, because a file
 * could tell them who agreed.
 */
@Tag(name = "Research data (admins only)")
@RequestMapping("/api/admin/research-data")
@RestController
public class ResearchDataController extends ApiController {

    @Autowired
    ResearchDataService researchDataService;

    @Operation(summary = "The files of research data made for a game, newest first, and which ones need replacing")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @GetMapping("/files")
    public List<ResearchDataFileInfo> files(@Parameter(name = "gameId") @RequestParam long gameId) {
        return researchDataService.listFiles(gameId);
    }

    @Operation(summary = "How many players are left out of the file of a game because they agreed only to a test briefing")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @GetMapping("/left-out")
    public int leftOut(@Parameter(name = "gameId") @RequestParam long gameId) {
        return researchDataService.countLeftOut(gameId);
    }

    @Operation(summary = "Make a .zip file of research data for a game, after grades are final, and record who it is for")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/file")
    public ResponseEntity<byte[]> makeFile(
            @Parameter(name = "gameId") @RequestParam long gameId,
            @Parameter(name = "madeFor", description = "who the file is for, such as a research team") @RequestParam String madeFor,
            @Parameter(name = "gradesFinal", description = "true to confirm that grades are final") @RequestParam boolean gradesFinal)
            throws IOException {
        ResearchDataService.Download download = researchDataService.makeFile(
                getCurrentUser().getUser(), gameId, madeFor, gradesFinal, Instant.now());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + download.fileName())
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(download.content());
    }

    @Operation(summary = "Make the list of names and participant numbers in the research data of a game, after grades are final, and record who it is for")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/names")
    public ResponseEntity<byte[]> makeNamesList(
            @Parameter(name = "gameId") @RequestParam long gameId,
            @Parameter(name = "madeFor", description = "who the list is for, such as the person who links the homework") @RequestParam String madeFor,
            @Parameter(name = "gradesFinal", description = "true to confirm that grades are final") @RequestParam boolean gradesFinal)
            throws IOException {
        ResearchDataService.Download download = researchDataService.makeNamesList(
                getCurrentUser().getUser(), gameId, madeFor, gradesFinal, Instant.now());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + download.fileName())
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(download.content());
    }
}
