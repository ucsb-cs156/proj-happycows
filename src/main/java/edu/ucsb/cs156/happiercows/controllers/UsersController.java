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
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;

import java.time.Instant;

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