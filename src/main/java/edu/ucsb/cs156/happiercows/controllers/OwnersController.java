package edu.ucsb.cs156.happiercows.controllers;

import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.models.Owners;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Who owns each course and game. This is the only place that says who an
 * owner is, or that changes one, and only admins can use it. The endpoints
 * that create and edit courses and games do not take an owner.
 */
@Tag(name = "Owners of courses and games (admin only)")
@RequestMapping("/api/admin/owners")
@RestController
public class OwnersController extends ApiController {
    @Autowired
    CourseRepository courseRepository;

    @Autowired
    GameRepository gameRepository;

    @Autowired
    UserRepository userRepository;

    @Operation(summary = "Get the owner of each course and game, and everyone who can be one")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @GetMapping("")
    public Owners getOwners() {
        Map<Long, Long> courses = StreamSupport.stream(courseRepository.findAll().spliterator(), false)
                .filter(course -> course.getOwnerId() != null)
                .collect(Collectors.toMap(Course::getId, Course::getOwnerId));
        Map<Long, Long> games = StreamSupport.stream(gameRepository.findAll().spliterator(), false)
                .filter(game -> game.getOwnerId() != null)
                .collect(Collectors.toMap(Game::getId, Game::getOwnerId));
        return new Owners(userRepository.findPossibleOwners(), courses, games);
    }

    @Operation(summary = "Change the owner of a course")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PutMapping("/course")
    public ResponseEntity<Object> changeCourseOwner(
            @Parameter(name = "courseId") @RequestParam Long courseId,
            @Parameter(name = "ownerId", description = "the id of an instructor or admin; leave it out for no owner")
            @RequestParam(required = false) Long ownerId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new EntityNotFoundException(Course.class, courseId));
        if (!canOwn(ownerId)) {
            return cannotOwn(ownerId);
        }
        course.setOwnerId(ownerId);
        courseRepository.save(course);
        return ResponseEntity.ok(genericMessage("Owner of course with id %d changed".formatted(courseId)));
    }

    @Operation(summary = "Change the owner of a game")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PutMapping("/game")
    public ResponseEntity<Object> changeGameOwner(
            @Parameter(name = "gameId") @RequestParam Long gameId,
            @Parameter(name = "ownerId", description = "the id of an instructor or admin; leave it out for no owner")
            @RequestParam(required = false) Long ownerId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new EntityNotFoundException(Game.class, gameId));
        if (!canOwn(ownerId)) {
            return cannotOwn(ownerId);
        }
        game.setOwnerId(ownerId);
        gameRepository.save(game);
        return ResponseEntity.ok(genericMessage("Owner of game with id %d changed".formatted(gameId)));
    }

    private boolean canOwn(Long ownerId) {
        if (ownerId == null) {
            return true; // no owner
        }
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new EntityNotFoundException(User.class, ownerId));
        return owner.isAdmin() || owner.isInstructor();
    }

    private ResponseEntity<Object> cannotOwn(Long ownerId) {
        return ResponseEntity.badRequest().body(
                genericMessage("User with id %d is not an instructor or an admin".formatted(ownerId)));
    }
}
