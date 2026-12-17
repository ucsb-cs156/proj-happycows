package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.models.PossibleOwner;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Verifies that the users.picture_url column can store values longer than the
 * default JPA/Hibernate 255 character limit for String columns. This is a
 * regression test for issue #295: users whose Google OAuth profile picture
 * URL exceeded 255 characters were unable to log in because the column was a
 * plain VARCHAR(255).
 */
@DataJpaTest
public class UserRepositoryTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private GameRepository gameRepository;

    @Test
    void can_save_and_load_user_with_picture_url_longer_than_255_characters() {
        String longPictureUrl = "https://lh3.googleusercontent.com/a/" + "a".repeat(300);

        User user = User.builder()
                .email("longpictureurl@example.org")
                .pictureUrl(longPictureUrl)
                .build();

        User savedUser = userRepository.save(user);
        User loadedUser = userRepository.findById(savedUser.getId()).get();

        assertEquals(longPictureUrl, loadedUser.getPictureUrl());
    }

    private User save(String fullName, boolean admin, boolean instructor) {
        return userRepository.save(User.builder()
                .fullName(fullName)
                .email(fullName.toLowerCase() + "@ucsb.edu")
                .admin(admin)
                .instructor(instructor)
                .build());
    }

    @Test
    void possible_owners_are_admins_instructors_and_those_who_own_something_already() {
        User ownsCourse = save("Dee", false, false);
        User ownsGame = save("Cal", false, false);
        User both = save("Bea", true, true);
        User instructor = save("Eli", false, true);
        User admin = save("Ana", true, false);
        save("Player", false, false);
        courseRepository.save(Course.builder().ownerId(ownsCourse.getId()).build());
        courseRepository.save(Course.builder().build()); // no owner
        gameRepository.save(Game.builder().ownerId(ownsGame.getId()).lastDate(LocalDateTime.now()).build());
        gameRepository.save(Game.builder().lastDate(LocalDateTime.now()).build()); // no owner

        assertEquals(
                List.of(
                        new PossibleOwner(admin.getId(), "Ana", "ana@ucsb.edu", true),
                        new PossibleOwner(both.getId(), "Bea", "bea@ucsb.edu", true),
                        new PossibleOwner(ownsGame.getId(), "Cal", "cal@ucsb.edu", false),
                        new PossibleOwner(ownsCourse.getId(), "Dee", "dee@ucsb.edu", false),
                        new PossibleOwner(instructor.getId(), "Eli", "eli@ucsb.edu", true)),
                userRepository.findPossibleOwners());
    }
}
