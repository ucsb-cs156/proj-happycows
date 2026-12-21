package edu.ucsb.cs156.happiercows.services;

import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Staff;
import edu.ucsb.cs156.happiercows.entities.Student;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.CourseManagementDeniedException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.GameCourseOwnerMismatchException;
import edu.ucsb.cs156.happiercows.errors.GameOwnerChangeDeniedException;
import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.StaffRepository;
import edu.ucsb.cs156.happiercows.repositories.StudentRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.utilities.CanonicalFormConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Who may do what with a course.
 *
 * <ul>
 * <li>Who may play in a course-linked Game: anyone whose email appears on
 * the roster (as a Student or Staff member) of the course the Game is
 * linked to. See issue #251.</li>
 * <li>Who may manage a course: admins, and the instructor who owns it. See
 * {@link #canManageCourse} and issue #437.</li>
 * </ul>
 */
@Service
public class CourseAccessService {

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private UserRepository userRepository;

    /**
     * Whether this user may manage this course: change or delete it, and
     * manage its students, staff and participation grades. This is the only
     * place that rule is written down.
     *
     * <p>Admins may manage every course. An instructor may manage only the
     * courses that they own, so a course with no owner is for admins only.
     *
     * <p>Roles are read from the request's granted authorities, the same ones
     * {@code @PreAuthorize} checks. RoleUserInterceptor sets them from the
     * database on every request, so a role that was taken away no longer
     * counts.
     */
    public boolean canManageCourse(CurrentUser currentUser, Course course) {
        if (hasRole(currentUser, "ROLE_ADMIN")) {
            return true;
        }
        return hasRole(currentUser, "ROLE_INSTRUCTOR") && isOwner(currentUser, course);
    }

    private static boolean isOwner(CurrentUser currentUser, Course course) {
        return Objects.equals(course.getOwnerId(), currentUser.getUser().getId());
    }

    /**
     * Returns the course with this id, if the current user may manage it.
     *
     * @throws EntityNotFoundException if there is no such course
     * @throws CourseManagementDeniedException if the user may not manage it
     */
    public Course findCourseToManage(CurrentUser currentUser, Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new EntityNotFoundException(Course.class, courseId));
        if (!canManageCourse(currentUser, course)) {
            throw new CourseManagementDeniedException(courseId);
        }
        return course;
    }

    /**
     * Refuses the request unless the current user may manage the course with
     * this id. For the endpoints about one course's students, staff and
     * grades, which take a course id but do not need the course itself.
     *
     * <p>Admins are let through without looking the course up, so they can
     * still manage students and staff who are in no course (a null id), as
     * they could before instructors existed.
     *
     * @throws EntityNotFoundException if there is no such course
     * @throws CourseManagementDeniedException if the user may not manage it
     */
    public void checkCanManageCourse(CurrentUser currentUser, Long courseId) {
        if (hasRole(currentUser, "ROLE_ADMIN")) {
            return;
        }
        if (courseId == null) {
            throw new CourseManagementDeniedException(null);
        }
        findCourseToManage(currentUser, courseId);
    }

    /**
     * Refuses the request unless a game may be linked to the course with
     * this id (#438): the current user must be able to manage the course, and
     * the game and the course must have the same owner, whether an instructor
     * or an admin. A game may always be in no course (a null id).
     *
     * @param gameOwnerId the id of the game's owner, or null if it has none
     * @param gameName the name of the game, for the message
     * @throws EntityNotFoundException if there is no such course
     * @throws CourseManagementDeniedException if the user may not manage it
     * @throws GameCourseOwnerMismatchException if the owners differ
     */
    public void checkCanLinkGameToCourse(
            CurrentUser currentUser, Long gameOwnerId, String gameName, Long courseId) {
        if (courseId == null) {
            return;
        }
        Course course = findCourseToManage(currentUser, courseId);
        if (!Objects.equals(gameOwnerId, course.getOwnerId())) {
            throw new GameCourseOwnerMismatchException(
                    "\"%s\"".formatted(gameName),
                    ownerName(gameOwnerId),
                    describe(course),
                    ownerName(course.getOwnerId()));
        }
    }

    /**
     * Refuses the request if the game is in a course that this user does not
     * own (#479), because a game and its course must have the same owner. A
     * game in no course, or whose course was deleted, may have any owner.
     *
     * @throws GameOwnerChangeDeniedException if somebody else, or nobody, owns
     *     the game's course
     */
    public void checkCanChangeGameOwner(Game game, Long newOwnerId) {
        if (game.getCourseId() == null) {
            return;
        }
        courseRepository.findById(game.getCourseId())
                .filter(course -> !Objects.equals(course.getOwnerId(), newOwnerId))
                .ifPresent(course -> {
                    throw new GameOwnerChangeDeniedException(
                            "\"%s\"".formatted(game.getName()),
                            describe(course),
                            ownerName(course.getOwnerId()));
                });
    }

    private static String describe(Course course) {
        return "%s - %s (%s)".formatted(course.getCode(), course.getName(), course.getTerm());
    }

    /** The owner's full name, or their email if they have none; null for no owner. */
    private String ownerName(Long ownerId) {
        if (ownerId == null) {
            return null;
        }
        return userRepository.findById(ownerId)
                .map(user -> user.getFullName() != null ? user.getFullName() : user.getEmail())
                .orElse("the user with id %d".formatted(ownerId));
    }

    /**
     * The courses this user may manage: every course for an admin, and their
     * own courses for an instructor.
     */
    public List<Course> getCoursesUserCanManage(CurrentUser currentUser) {
        return getCourses(course -> canManageCourse(currentUser, course));
    }

    /**
     * The courses that this user owns. Unlike {@link #getCoursesUserCanManage},
     * for an admin this is not every course (#496).
     */
    public List<Course> getCoursesUserOwns(CurrentUser currentUser) {
        return getCourses(course -> isOwner(currentUser, course));
    }

    private List<Course> getCourses(Predicate<Course> condition) {
        return StreamSupport.stream(courseRepository.findAll().spliterator(), false)
                .filter(condition)
                .collect(Collectors.toList());
    }

    private static boolean hasRole(CurrentUser currentUser, String role) {
        return currentUser.getRoles().stream()
                .anyMatch(authority -> role.equals(authority.getAuthority()));
    }

    /**
     * A user is eligible for a course-linked game if they are an admin, or
     * if their email appears on the course's roster of students or staff.
     * A game with no course (courseId == null) is open to everyone.
     */
    public boolean isEligibleForGame(User user, Game game) {
        if (game.getCourseId() == null) {
            return true;
        }
        if (user.isAdmin()) {
            return true;
        }
        return getCourseIdsForUser(user).contains(game.getCourseId());
    }

    /**
     * Returns the distinct list of course ids for which this user's email
     * appears on the roster as a student or as staff.
     *
     * <p>Roster emails are compared to the user's email using
     * {@link CanonicalFormConverter#areEquivalentEmails}, not exact string
     * equality, so that a roster row uploaded with a stale/non-canonical
     * email (e.g. an old {@code @umail.ucsb.edu} entry that predates this
     * fix, or one that slips in from a school whose export format isn't
     * fully normalized) still matches a student logging in with the
     * canonical form of the same address. See issue #278.
     */
    public List<Long> getCourseIdsForUser(User user) {
        List<Long> courseIds = new ArrayList<>();
        String email = user.getEmail();

        for (Student student : studentRepository.findAll()) {
            if (student.getCourseId() != null
                    && !courseIds.contains(student.getCourseId())
                    && CanonicalFormConverter.areEquivalentEmails(student.getEmail(), email)) {
                courseIds.add(student.getCourseId());
            }
        }

        for (Staff staff : staffRepository.findAll()) {
            if (staff.getCourseId() != null
                    && !courseIds.contains(staff.getCourseId())
                    && CanonicalFormConverter.areEquivalentEmails(staff.getEmail(), email)) {
                courseIds.add(staff.getCourseId());
            }
        }

        return courseIds;
    }

    /**
     * Returns the Student roster row that corresponds to this user, for the
     * course linked to the given game - but only if the game is actually
     * linked to a course. Used to decide whether a FarmerActivity row should
     * be recorded for a play-page view or a buy/sell action: activity is
     * only tracked for course-linked games, and only for users whose email
     * matches a student on that course's roster (see issue #291), using the
     * same canonical-email-matching rule as {@link #getCourseIdsForUser}.
     */
    public Optional<Student> findMatchingStudentForCourseLinkedGame(User user, Game game) {
        if (game.getCourseId() == null) {
            return Optional.empty();
        }

        String email = user.getEmail();

        for (Student student : studentRepository.findByCourseId(game.getCourseId())) {
            if (CanonicalFormConverter.areEquivalentEmails(student.getEmail(), email)) {
                return Optional.of(student);
            }
        }

        return Optional.empty();
    }
}
