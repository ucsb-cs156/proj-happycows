package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.models.PossibleOwner;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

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

    @Autowired
    private ConsentBriefingRepository consentBriefingRepository;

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
        User ownsBriefing = save("Fay", false, false);
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setOwnerId(ownsBriefing.getId());
        consentBriefingRepository.save(briefing);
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
                        new PossibleOwner(instructor.getId(), "Eli", "eli@ucsb.edu", true),
                        new PossibleOwner(ownsBriefing.getId(), "Fay", "fay@ucsb.edu", false)),
                userRepository.findPossibleOwners());
    }

    private User person(String email, String givenName, String familyName, String fullName) {
        return userRepository.save(User.builder()
                .email(email).givenName(givenName).familyName(familyName).fullName(fullName).build());
    }

    private Page<User> search(String text, PageRequest pageRequest) {
        return userRepository
                .findByEmailContainingIgnoreCaseOrGivenNameContainingIgnoreCaseOrFamilyNameContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                        text, text, text, text, pageRequest);
    }

    private static List<String> emails(Page<User> page) {
        return page.getContent().stream().map(User::getEmail).toList();
    }

    // Each of these users has "auch" in just one of the four fields (see issue #490).
    @Test
    void search_finds_part_of_the_email_or_of_any_name_ignoring_case() {
        person("a-gaucho@ucsb.edu", "Ann", "Ames", "Ann Ames");
        person("b@ucsb.edu", "Gauchita", "Baker", "Bea Baker");
        person("c@ucsb.edu", "Cal", "Rauch", "Cal R.");
        person("d@ucsb.edu", "Dee", "Dunn", "Dee \"Gaucho\" Dunn");
        person("e@ucsb.edu", "Eve", "Evans", "Eve Evans");
        person("f@ucsb.edu", null, null, null);

        Page<User> found = search("AUCH", PageRequest.of(0, 10, Sort.by("email")));

        assertEquals(List.of("a-gaucho@ucsb.edu", "b@ucsb.edu", "c@ucsb.edu", "d@ucsb.edu"), emails(found));
        assertEquals(4, found.getTotalElements());
    }

    @Test
    void search_returns_one_page_at_a_time() {
        person("ann@ucsb.edu", "Ann", "Gaucho", "Ann Gaucho");
        person("bea@ucsb.edu", "Bea", "Gaucho", "Bea Gaucho");
        person("cal@ucsb.edu", "Cal", "Gaucho", "Cal Gaucho");
        person("dee@ucsb.edu", "Dee", "Storke", "Dee Storke");

        Page<User> second = search("gaucho", PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "email")));

        assertEquals(List.of("ann@ucsb.edu"), emails(second));
        assertEquals(3, second.getTotalElements());
        assertEquals(2, second.getTotalPages());
    }

    // When many users have the same value, as when sorting by whether they are
    // an admin, the id decides their order, so no one is on two pages.
    @Test
    void every_user_is_on_exactly_one_page_when_sorted_by_a_column_with_ties() {
        User first = person("z@ucsb.edu", "Zed", "Z", "Zed Z");
        User second = person("y@ucsb.edu", "Yan", "Y", "Yan Y");
        User third = person("x@ucsb.edu", "Xia", "X", "Xia X");
        Sort byAdminThenId = Sort.by("admin").and(Sort.by("id"));

        assertEquals(List.of(first.getEmail(), second.getEmail()),
                emails(userRepository.findAll(PageRequest.of(0, 2, byAdminThenId))));
        assertEquals(List.of(third.getEmail()),
                emails(userRepository.findAll(PageRequest.of(1, 2, byAdminThenId))));
    }
}
