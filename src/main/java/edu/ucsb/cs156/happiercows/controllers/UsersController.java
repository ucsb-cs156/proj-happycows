package edu.ucsb.cs156.happiercows.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.InvalidPageRequestException;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@Tag(name="User information (admin only)")
@RequestMapping("/api/admin/users")
@RestController
public class UsersController extends ApiController {
    @Autowired
    UserRepository userRepository;

    @Autowired
    ObjectMapper mapper;

    @Operation(summary = "Get a list of all users")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @GetMapping("")
    public ResponseEntity<String> users()
            throws JsonProcessingException {
        Iterable<User> users = userRepository.findAll();
        String body = mapper.writeValueAsString(users);
        return ResponseEntity.ok().body(body);
    }
    
    @Operation(summary = "Get one page of all users, sorted")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @GetMapping(value = "", params = {"page", "pageSize", "sortField", "sortDirection"})
    public Page<User> usersPaged(
            @Parameter(name = "page", description = "which page, from 0", example = "0") @RequestParam int page,
            @Parameter(name = "pageSize", description = "users on each page", example = "20") @RequestParam int pageSize,
            @Parameter(name = "sortField", description = "field to sort by", example = "email") @RequestParam String sortField,
            @Parameter(name = "sortDirection", description = "ASC or DESC", example = "ASC") @RequestParam String sortDirection) {
        return userRepository.findAll(pageRequest(page, pageSize, sortField, sortDirection));
    }

    @Operation(summary = "Get one page of the users whose email address or name contains some text, ignoring case")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @GetMapping("/q")
    public Page<User> usersByNameOrEmail(
            @Parameter(name = "searchString", description = "text to look for in the email address, first name, last name and full name", example = "gaucho") @RequestParam String searchString,
            @Parameter(name = "page", description = "which page, from 0", example = "0") @RequestParam int page,
            @Parameter(name = "pageSize", description = "users on each page", example = "20") @RequestParam int pageSize,
            @Parameter(name = "sortField", description = "field to sort by", example = "email") @RequestParam String sortField,
            @Parameter(name = "sortDirection", description = "ASC or DESC", example = "ASC") @RequestParam String sortDirection) {
        return userRepository
                .findByEmailContainingIgnoreCaseOrGivenNameContainingIgnoreCaseOrFamilyNameContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                        searchString, searchString, searchString, searchString,
                        pageRequest(page, pageSize, sortField, sortDirection));
    }

    /** The columns of the admins' Users table that can be sorted */
    static final List<String> SORT_FIELDS =
            List.of("id", "email", "givenName", "familyName", "lastOnline", "admin", "instructor", "suspended");

    static final List<String> SORT_DIRECTIONS = List.of("ASC", "DESC");

    /**
     * Users with the same value, such as all those who are not admins, are
     * then in the order of their ids, so that each one is on exactly one page.
     */
    private static PageRequest pageRequest(int page, int pageSize, String sortField, String sortDirection) {
        if (page < 0) {
            throw new InvalidPageRequestException("page must be 0 or more, not %d".formatted(page));
        }
        if (pageSize < 1) {
            throw new InvalidPageRequestException("pageSize must be 1 or more, not %d".formatted(pageSize));
        }
        if (!SORT_FIELDS.contains(sortField)) {
            throw new InvalidPageRequestException(
                    "%s is not a valid sort field. Valid values are %s".formatted(sortField, SORT_FIELDS));
        }
        if (!SORT_DIRECTIONS.contains(sortDirection)) {
            throw new InvalidPageRequestException(
                    "%s is not a valid sort direction. Valid values are %s".formatted(sortDirection, SORT_DIRECTIONS));
        }
        Sort sort = Sort.by(Sort.Direction.fromString(sortDirection), sortField).and(Sort.by("id"));
        return PageRequest.of(page, pageSize, sort);
    }

    @Operation(summary = "Suspend a user by id")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/suspend")
    public Object suspendUser(@Parameter(name="userId") @RequestParam long userId ) throws JsonProcessingException {

        User user = userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException(User.class, userId));

        user.setSuspended(true);
        userRepository.save(user);
        return genericMessage("User with id %d suspended".formatted(userId));
    }

    @Operation(summary="Restore a user by id")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/restore")
    public Object restoreUser(@Parameter(name="userId") @RequestParam long userId ) throws JsonProcessingException {
        User user = userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException(User.class, userId));

        user.setSuspended(false);
        userRepository.save(user);
        return genericMessage("User with id %d restored".formatted(userId));
    }

    @Operation(summary="Make a user an instructor by id")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/makeInstructor")
    public Object makeInstructor(@Parameter(name="userId") @RequestParam long userId ) {
        User user = userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException(User.class, userId));

        user.setInstructor(true);
        userRepository.save(user);
        return genericMessage("User with id %d is now an instructor".formatted(userId));
    }

    @Operation(summary="Remove the instructor role from a user by id")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/removeInstructor")
    public Object removeInstructor(@Parameter(name="userId") @RequestParam long userId ) {
        User user = userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException(User.class, userId));

        user.setInstructor(false);
        userRepository.save(user);
        return genericMessage("User with id %d is no longer an instructor".formatted(userId));
    }

    @Operation(summary="Put a user on chat cooldown for a number of seconds (0 clears it)")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/chatCooldown")
    public Object chatCooldown(@Parameter(name="userId") @RequestParam long userId,
                               @Parameter(name="seconds") @RequestParam long seconds) {
        if (seconds < 0) {
            return ResponseEntity.badRequest().body(genericMessage("seconds must be >= 0"));
        }
        User user = userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException(User.class, userId));

        user.setChatCooldownUntil(Instant.now().plusSeconds(seconds));
        userRepository.save(user);
        return genericMessage("User with id %d on chat cooldown for %d seconds".formatted(userId, seconds));
    }
}