package edu.ucsb.cs156.happiercows.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;

import edu.ucsb.cs156.happiercows.entities.Announcement;
import edu.ucsb.cs156.happiercows.repositories.AnnouncementRepository;

import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.services.GameAccessService;

import org.springframework.security.core.Authentication;
import edu.ucsb.cs156.happiercows.utilities.PacificTimeUtils;
import java.time.LocalDateTime;
import java.util.Date;


import java.util.Optional;
import java.util.Objects;

@Tag(name = "Announcements")
@RequestMapping("/api/announcements")
@RestController
@Slf4j
public class AnnouncementsController extends ApiController{

    private static final int ANNOUNCEMENT_TEXT_MAX_LENGTH = 255;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private GameAccessService gameAccessService;

    @Autowired
    ObjectMapper mapper;


    @Operation(summary = "Create an announcement", description = "Create an announcement associated with a specific game")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    @PostMapping("/post")
    public ResponseEntity<Object> createAnnouncement(
        @Parameter(description = "The id of the common") @RequestParam Long gameId,
        @Parameter(description = "The datetime at which the announcement will be shown (defaults to current time)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
        @Parameter(description = "The datetime at which the announcement will stop being shown (optional)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
        @Parameter(description = "The announcement to be sent out") @RequestParam String announcementText) {

        User user = getCurrentUser().getUser();
        Long userId = user.getId();

        // A manager need not be a player in the game.
        if (!canManageGame(gameId)){
            log.info("User is not an admin");
            Optional<Farmer> farmerLookup = farmerRepository.findByGameIdAndUserId(gameId, userId);

            if (!farmerLookup.isPresent()) {
                return ResponseEntity.badRequest().body("Game_id must exist.");
            }
        }

        if (startDate == null) { 
            log.info("Start date not specified. Defaulting to current date.");
            startDate = LocalDateTime.now(PacificTimeUtils.ZONE);
        }

        if (announcementText.isBlank()) {
            return ResponseEntity.badRequest().body("Announcement cannot be empty.");
        }
        if (announcementText.length() > ANNOUNCEMENT_TEXT_MAX_LENGTH) {
            return ResponseEntity.badRequest().body(
                String.format("Announcement must be %d characters or fewer.", ANNOUNCEMENT_TEXT_MAX_LENGTH));
        }
        if (endDate != null && startDate.isAfter(endDate)) {
            return ResponseEntity.badRequest().body("Start date must be before end date.");
        }

        Date startDateAsDate = toDate(startDate);
        Date endDateAsDate = endDate == null ? null : toDate(endDate);

        // Create the announcement
        Announcement announcementObj = Announcement.builder()
        .gameId(gameId)
        .startDate(startDateAsDate)
        .endDate(endDateAsDate)
        .announcementText(announcementText)
        .build();

        // Save the announcement
        announcementRepository.save(announcementObj);

        return ResponseEntity.ok(announcementObj);
    }

    @Operation(summary = "Get all announcements", description = "Get all announcements associated with a specific game.")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    @GetMapping("/getbygameid")
    public ResponseEntity<Object> getAnnouncements(@Parameter(description = "The id of the common") @RequestParam Long gameId) {

        // A manager need not be a player in the game.
        if (!canManageGame(gameId)){
            log.info("User is not an admin");
            User user = getCurrentUser().getUser();
            Long userId = user.getId();
            Optional<Farmer> farmerLookup = farmerRepository.findByGameIdAndUserId(gameId, userId);

            if (!farmerLookup.isPresent()) {
                return ResponseEntity.badRequest().body("Game_id must exist.");
            }
        }

        int MAX_ANNOUNCEMENTS = 1000;
        Page<Announcement> announcements = announcementRepository.findByGameId(gameId, PageRequest.of(0, MAX_ANNOUNCEMENTS, Sort.by("startDate").descending()));
        return ResponseEntity.ok(announcements);
    }

    @Operation(summary = "Get current announcements", description = "Get current announcements for a game.")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    @GetMapping("/current")
    public ResponseEntity<Object> getCurrentAnnouncements(
        @Parameter(description = "The id of the game") @RequestParam Long gameId) {

        User user = getCurrentUser().getUser();
        Long userId = user.getId();

        if (!canManageGame(gameId)) {
            Optional<Farmer> farmerLookup =
                farmerRepository.findByGameIdAndUserId(gameId, userId);

            if (!farmerLookup.isPresent()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("User is not a member of this game.");
            }
        }

        int MAX_ANNOUNCEMENTS = 1000;
        Page<Announcement> announcements =
            announcementRepository.findCurrentByGameId(
                gameId,
                PageRequest.of(0, MAX_ANNOUNCEMENTS, Sort.by("startDate").descending())
            );

        return ResponseEntity.ok(announcements.getContent());
    }

    @Operation(summary = "Get announcements by id", description = "Get announcement by its id.")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    @GetMapping("/getbyid")
    public ResponseEntity<Object> getAnnouncementById(@Parameter(description = "The id of the announcement") @RequestParam Long id) {

        Optional<Announcement> announcementLookup = announcementRepository.findByAnnouncementId(id);
        if (!announcementLookup.isPresent()) {
            return ResponseEntity.badRequest().body("Cannot find announcement. id is invalid.");

        }
        return ResponseEntity.ok(announcementLookup.get());
    }

    @Operation(summary = "Edit an announcement", description = "Edit an announcement by its id.")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    @PutMapping("/put")
    public ResponseEntity<Object> editAnnouncement(
        @Parameter(description = "The id of the announcement") @RequestParam Long id,
        @Parameter(description = "The id of the common") @RequestParam Long gameId,
        @Parameter(description = "The datetime at which the announcement will be shown (defaults to current time)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
        @Parameter(description = "The datetime at which the announcement will stop being shown (optional)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
        @Parameter(description = "The announcement to be sent out") @RequestParam String announcementText) {

        User user = getCurrentUser().getUser();
        Long userId = user.getId();

        if (announcementText.isBlank()) {
            return ResponseEntity.badRequest().body("Announcement cannot be empty.");
        }
        if (announcementText.length() > ANNOUNCEMENT_TEXT_MAX_LENGTH) {
            return ResponseEntity.badRequest().body(
                String.format("Announcement must be %d characters or fewer.", ANNOUNCEMENT_TEXT_MAX_LENGTH));
        }

        if (startDate == null) {
            log.info("Start date not specified. Defaulting to current date.");
            startDate = LocalDateTime.now(PacificTimeUtils.ZONE);
        }

        if (endDate != null && startDate.isAfter(endDate)) {
            return ResponseEntity.badRequest().body("Start date must be before end date.");
        }

        Date startDateAsDate = toDate(startDate);
        Date endDateAsDate = endDate == null ? null : toDate(endDate);

        Optional<Announcement> announcementLookup = announcementRepository.findByAnnouncementId(id);

        if (!announcementLookup.isPresent()) {
            return ResponseEntity.badRequest().body("Announcement could not be found. Invalid id.");
        }

        Announcement announcementObj = announcementLookup.get();
        if (!Objects.equals(gameId, announcementObj.getGameId())) {
            return ResponseEntity.badRequest().body("Game_id does not match announcement.");
        }
        if (!canManageGame(announcementObj.getGameId())
                && !farmerRepository.findByGameIdAndUserId(announcementObj.getGameId(), userId).isPresent()) {
            return ResponseEntity.badRequest().body("Game_id must exist.");
        }
        announcementObj.setStartDate(startDateAsDate);
        announcementObj.setEndDate(endDateAsDate);
        announcementObj.setAnnouncementText(announcementText);

        // Save the announcement
        announcementRepository.save(announcementObj);
        return ResponseEntity.ok(announcementObj);
    }


    @Operation(summary = "Delete an announcement", description = "Delete an announcement associated with an id")
    @PreAuthorize("hasAnyRole('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    @DeleteMapping("/delete")
    public ResponseEntity<Object> deleteAnnouncement(@Parameter(description = "The id of the chat message") @RequestParam Long id) {

        Optional<Announcement> announcementLookup = announcementRepository.findByAnnouncementId(id);
        if (!announcementLookup.isPresent()) {
            return ResponseEntity.badRequest().body("Cannot find announcement. id is invalid.");
        }
        Announcement announcementObj = announcementLookup.get();

        gameAccessService.checkCanManageGame(getCurrentUser(), announcementObj.getGameId());

        announcementRepository.delete(announcementObj);
        return ResponseEntity.ok(announcementObj);
    }

    private Date toDate(LocalDateTime localDateTime) {
        return Date.from(localDateTime.atZone(PacificTimeUtils.ZONE).toInstant());
    }

    private boolean canManageGame(Long gameId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            return true;
        }
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_INSTRUCTOR"))
            && gameRepository.findById(gameId)
                .map(game -> gameAccessService.canManageGame(getCurrentUser(), game)).orElse(false);
    }

}