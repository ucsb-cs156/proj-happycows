package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Staff;
import edu.ucsb.cs156.happiercows.entities.Student;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.CourseManagementDeniedException;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.errors.GameCourseOwnerMismatchException;
import edu.ucsb.cs156.happiercows.errors.GameOwnerChangeDeniedException;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.StaffRepository;
import edu.ucsb.cs156.happiercows.repositories.StudentRepository;

@ExtendWith(SpringExtension.class)
@Import(CourseAccessService.class)
@ContextConfiguration
public class CourseAccessServiceTests {

    @MockBean
    StudentRepository studentRepository;

    @MockBean
    StaffRepository staffRepository;

    @MockBean
    CourseRepository courseRepository;

    @MockBean
    UserRepository userRepository;

    @Autowired
    CourseAccessService courseAccessService;

    @Test
    public void game_with_no_course_is_open_to_everyone() {
        User user = User.builder().email("regular@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(null).build();

        assertTrue(courseAccessService.isEligibleForGame(user, game));
    }

    @Test
    public void admin_is_always_eligible_for_a_course_linked_game() {
        User admin = User.builder().email("admin@ucsb.edu").admin(true).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        when(studentRepository.findAll()).thenReturn(new ArrayList<>());
        when(staffRepository.findAll()).thenReturn(new ArrayList<>());

        assertTrue(courseAccessService.isEligibleForGame(admin, game));
    }

    @Test
    public void student_on_roster_is_eligible() {
        User user = User.builder().email("student@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Student student = Student.builder().email("student@ucsb.edu").courseId(5L).build();
        List<Student> students = new ArrayList<>();
        students.add(student);

        when(studentRepository.findAll()).thenReturn(students);
        when(staffRepository.findAll()).thenReturn(new ArrayList<>());

        assertTrue(courseAccessService.isEligibleForGame(user, game));
    }

    @Test
    public void staff_on_roster_is_eligible() {
        User user = User.builder().email("staff@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Staff staff = Staff.builder().email("staff@ucsb.edu").courseId(5L).build();
        List<Staff> staffList = new ArrayList<>();
        staffList.add(staff);

        when(studentRepository.findAll()).thenReturn(new ArrayList<>());
        when(staffRepository.findAll()).thenReturn(staffList);

        assertTrue(courseAccessService.isEligibleForGame(user, game));
    }

    @Test
    public void user_not_on_roster_is_not_eligible() {
        User user = User.builder().email("outsider@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        when(studentRepository.findAll()).thenReturn(new ArrayList<>());
        when(staffRepository.findAll()).thenReturn(new ArrayList<>());

        assertFalse(courseAccessService.isEligibleForGame(user, game));
    }

    @Test
    public void student_on_roster_for_a_different_course_is_not_eligible() {
        User user = User.builder().email("student@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Student student = Student.builder().email("student@ucsb.edu").courseId(99L).build();
        List<Student> students = new ArrayList<>();
        students.add(student);

        when(studentRepository.findAll()).thenReturn(students);
        when(staffRepository.findAll()).thenReturn(new ArrayList<>());

        assertFalse(courseAccessService.isEligibleForGame(user, game));
    }

    @Test
    public void student_on_roster_with_umail_domain_matches_user_logging_in_with_ucsb_domain() {
        // See issue #278: a roster row uploaded (or left over from before the
        // CanonicalFormConverter fix) with the @umail.ucsb.edu form must
        // still match a student whose Google login email is @ucsb.edu.
        User user = User.builder().email("student@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Student student = Student.builder().email("student@umail.ucsb.edu").courseId(5L).build();
        List<Student> students = new ArrayList<>();
        students.add(student);

        when(studentRepository.findAll()).thenReturn(students);
        when(staffRepository.findAll()).thenReturn(new ArrayList<>());

        assertTrue(courseAccessService.isEligibleForGame(user, game));
    }

    @Test
    public void staff_on_roster_with_umail_domain_matches_user_logging_in_with_ucsb_domain() {
        User user = User.builder().email("staff@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Staff staff = Staff.builder().email("staff@umail.ucsb.edu").courseId(5L).build();
        List<Staff> staffList = new ArrayList<>();
        staffList.add(staff);

        when(studentRepository.findAll()).thenReturn(new ArrayList<>());
        when(staffRepository.findAll()).thenReturn(staffList);

        assertTrue(courseAccessService.isEligibleForGame(user, game));
    }

    @Test
    public void getCourseIdsForUser_returns_distinct_union_of_student_and_staff_courses() {
        User user = User.builder().email("both@ucsb.edu").admin(false).build();

        Student student1 = Student.builder().email("both@ucsb.edu").courseId(5L).build();
        Student student2 = Student.builder().email("both@ucsb.edu").courseId(6L).build();
        List<Student> students = new ArrayList<>();
        students.add(student1);
        students.add(student2);

        Staff staff = Staff.builder().email("both@ucsb.edu").courseId(6L).build();
        List<Staff> staffList = new ArrayList<>();
        staffList.add(staff);

        when(studentRepository.findAll()).thenReturn(students);
        when(staffRepository.findAll()).thenReturn(staffList);

        List<Long> courseIds = courseAccessService.getCourseIdsForUser(user);

        assertEquals(2, courseIds.size());
        assertTrue(courseIds.contains(5L));
        assertTrue(courseIds.contains(6L));
    }

    @Test
    public void getCourseIdsForUser_skips_null_course_ids_and_dedups_duplicates() {
        User user = User.builder().email("many@ucsb.edu").admin(false).build();

        Student studentWithNullCourse = Student.builder().email("many@ucsb.edu").courseId(null).build();
        Student studentNew = Student.builder().email("many@ucsb.edu").courseId(5L).build();
        Student studentDuplicate = Student.builder().email("many@ucsb.edu").courseId(5L).build();
        List<Student> students = new ArrayList<>();
        students.add(studentWithNullCourse);
        students.add(studentNew);
        students.add(studentDuplicate);

        Staff staffWithNullCourse = Staff.builder().email("many@ucsb.edu").courseId(null).build();
        Staff staffNew = Staff.builder().email("many@ucsb.edu").courseId(7L).build();
        Staff staffDuplicate = Staff.builder().email("many@ucsb.edu").courseId(7L).build();
        List<Staff> staffList = new ArrayList<>();
        staffList.add(staffWithNullCourse);
        staffList.add(staffNew);
        staffList.add(staffDuplicate);

        when(studentRepository.findAll()).thenReturn(students);
        when(staffRepository.findAll()).thenReturn(staffList);

        List<Long> courseIds = courseAccessService.getCourseIdsForUser(user);

        assertEquals(2, courseIds.size());
        assertTrue(courseIds.contains(5L));
        assertTrue(courseIds.contains(7L));
    }

    @Test
    public void getCourseIdsForUser_does_not_match_unrelated_emails() {
        User user = User.builder().email("someone@ucsb.edu").admin(false).build();

        Student student = Student.builder().email("someone-else@ucsb.edu").courseId(5L).build();
        List<Student> students = new ArrayList<>();
        students.add(student);

        Staff staff = Staff.builder().email("yet-another@ucsb.edu").courseId(6L).build();
        List<Staff> staffList = new ArrayList<>();
        staffList.add(staff);

        when(studentRepository.findAll()).thenReturn(students);
        when(staffRepository.findAll()).thenReturn(staffList);

        List<Long> courseIds = courseAccessService.getCourseIdsForUser(user);

        assertEquals(0, courseIds.size());
    }

    @Test
    public void findMatchingStudentForCourseLinkedGame_returns_empty_when_game_has_no_course() {
        User user = User.builder().email("student@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(null).build();

        assertEquals(
                Optional.empty(),
                courseAccessService.findMatchingStudentForCourseLinkedGame(user, game));
    }

    @Test
    public void findMatchingStudentForCourseLinkedGame_returns_matching_student() {
        User user = User.builder().email("student@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Student student = Student.builder().id(42L).email("student@ucsb.edu").courseId(5L).build();
        List<Student> students = new ArrayList<>();
        students.add(student);

        when(studentRepository.findByCourseId(5L)).thenReturn(students);

        assertEquals(
                Optional.of(student),
                courseAccessService.findMatchingStudentForCourseLinkedGame(user, game));
    }

    @Test
    public void findMatchingStudentForCourseLinkedGame_matches_umail_domain_canonically() {
        // See issue #278: a roster row with the @umail.ucsb.edu form must
        // still match a student logging in with the canonical @ucsb.edu form.
        User user = User.builder().email("student@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Student student =
                Student.builder().id(42L).email("student@umail.ucsb.edu").courseId(5L).build();
        List<Student> students = new ArrayList<>();
        students.add(student);

        when(studentRepository.findByCourseId(5L)).thenReturn(students);

        assertEquals(
                Optional.of(student),
                courseAccessService.findMatchingStudentForCourseLinkedGame(user, game));
    }

    @Test
    public void findMatchingStudentForCourseLinkedGame_returns_empty_when_no_student_matches() {
        User user = User.builder().email("outsider@ucsb.edu").admin(false).build();
        Game game = Game.builder().id(1L).courseId(5L).build();

        Student student = Student.builder().id(42L).email("someone-else@ucsb.edu").courseId(5L).build();
        List<Student> students = new ArrayList<>();
        students.add(student);

        when(studentRepository.findByCourseId(5L)).thenReturn(students);

        assertEquals(
                Optional.empty(),
                courseAccessService.findMatchingStudentForCourseLinkedGame(user, game));
    }

    // Who may manage a course (issue #437)

    private static final long ME = 7L;
    private static final long SOMEONE_ELSE = 8L;

    private final Course myCourse = Course.builder().id(1L).code("MINE").ownerId(ME).build();
    private final Course theirCourse = Course.builder().id(2L).code("THEIRS").name("Their Course").term("F26")
            .ownerId(SOMEONE_ELSE).build();
    private final Course nobodysCourse = Course.builder().id(3L).code("NOBODYS").name("Nobody's Course").term("S26")
            .ownerId(null).build();

    /** The current user, with id ME and these roles. */
    private CurrentUser currentUser(String... roles) {
        User user = User.builder().id(ME).email("me@ucsb.edu").build();
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(role));
        }
        return CurrentUser.builder().user(user).roles(authorities).build();
    }

    @Test
    public void admin_can_manage_every_course() {
        CurrentUser admin = currentUser("ROLE_ADMIN");

        assertTrue(courseAccessService.canManageCourse(admin, myCourse));
        assertTrue(courseAccessService.canManageCourse(admin, theirCourse));
        assertTrue(courseAccessService.canManageCourse(admin, nobodysCourse));
    }

    @Test
    public void instructor_can_manage_only_their_own_courses() {
        CurrentUser instructor = currentUser("ROLE_INSTRUCTOR");

        assertTrue(courseAccessService.canManageCourse(instructor, myCourse));
        assertFalse(courseAccessService.canManageCourse(instructor, theirCourse));
        assertFalse(courseAccessService.canManageCourse(instructor, nobodysCourse));
    }

    @Test
    public void owner_who_is_no_longer_an_instructor_cannot_manage_their_course() {
        // Removing the instructor role does not change the owner (#436), but
        // the owner can no longer manage the course.
        CurrentUser formerInstructor = currentUser();

        assertFalse(courseAccessService.canManageCourse(formerInstructor, myCourse));
    }

    @Test
    public void findCourseToManage_returns_a_course_the_user_can_manage() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(myCourse));

        assertSame(myCourse, courseAccessService.findCourseToManage(currentUser("ROLE_INSTRUCTOR"), 1L));
    }

    @Test
    public void findCourseToManage_refuses_a_course_the_user_cannot_manage() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));

        CourseManagementDeniedException e = assertThrows(CourseManagementDeniedException.class,
                () -> courseAccessService.findCourseToManage(currentUser("ROLE_INSTRUCTOR"), 2L));
        assertEquals("You cannot manage the course with id 2", e.getMessage());
    }

    @Test
    public void findCourseToManage_reports_a_course_that_does_not_exist() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException e = assertThrows(EntityNotFoundException.class,
                () -> courseAccessService.findCourseToManage(currentUser("ROLE_ADMIN"), 99L));
        assertEquals("Course with id 99 not found", e.getMessage());
    }

    @Test
    public void checkCanManageCourse_lets_admin_through_without_looking_up_the_course() {
        CurrentUser admin = currentUser("ROLE_ADMIN");

        // students and staff with no course, and course ids that do not exist,
        // are still the admin's to manage, as before #437
        courseAccessService.checkCanManageCourse(admin, null);
        courseAccessService.checkCanManageCourse(admin, 99L);

        verify(courseRepository, never()).findById(any());
    }

    @Test
    public void checkCanManageCourse_lets_instructor_manage_their_own_course() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(myCourse));

        courseAccessService.checkCanManageCourse(currentUser("ROLE_INSTRUCTOR"), 1L);

        verify(courseRepository).findById(1L);
    }

    @Test
    public void checkCanManageCourse_refuses_instructor_for_someone_elses_course() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));

        CourseManagementDeniedException e = assertThrows(CourseManagementDeniedException.class,
                () -> courseAccessService.checkCanManageCourse(currentUser("ROLE_INSTRUCTOR"), 2L));
        assertEquals("You cannot manage the course with id 2", e.getMessage());
    }

    @Test
    public void checkCanManageCourse_refuses_instructor_for_a_course_with_no_owner() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(nobodysCourse));

        assertThrows(CourseManagementDeniedException.class,
                () -> courseAccessService.checkCanManageCourse(currentUser("ROLE_INSTRUCTOR"), 3L));
    }

    @Test
    public void checkCanManageCourse_refuses_instructor_for_no_course() {
        CourseManagementDeniedException e = assertThrows(CourseManagementDeniedException.class,
                () -> courseAccessService.checkCanManageCourse(currentUser("ROLE_INSTRUCTOR"), null));
        assertEquals("Only an admin can manage students or staff who are not in a course", e.getMessage());

        verify(courseRepository, never()).findById(any());
    }

    @Test
    public void checkCanManageCourse_reports_a_course_that_does_not_exist_to_an_instructor() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> courseAccessService.checkCanManageCourse(currentUser("ROLE_INSTRUCTOR"), 99L));
    }

    // Linking a game to a course (#438)

    private static final String GAME = "Seths Common";
    private static final String RULE = " A game and its course must have the same owner."
            + " To link them, first change the owner of the game on the List Games page,"
            + " or of the course and all of its games on the Courses page.";

    private void ownersAre(User... users) {
        for (User user : users) {
            when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        }
    }

    private final User me = User.builder().id(ME).email("me@ucsb.edu").fullName("Me Myself").build();
    private final User someoneElse =
            User.builder().id(SOMEONE_ELSE).email("else@ucsb.edu").fullName("Someone Else").build();

    @Test
    public void checkCanLinkGameToCourse_lets_anyone_put_a_game_in_no_course() {
        courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_INSTRUCTOR"), ME, GAME, null);
        courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_ADMIN"), SOMEONE_ELSE, GAME, null);

        verify(courseRepository, never()).findById(any());
    }

    @Test
    public void checkCanLinkGameToCourse_lets_instructor_link_their_game_to_their_own_course() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(myCourse));

        courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_INSTRUCTOR"), ME, GAME, 1L);

        verify(courseRepository).findById(1L);
    }

    @Test
    public void checkCanLinkGameToCourse_refuses_instructor_for_someone_elses_course() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));

        CourseManagementDeniedException e = assertThrows(CourseManagementDeniedException.class,
                () -> courseAccessService.checkCanLinkGameToCourse(
                        currentUser("ROLE_INSTRUCTOR"), ME, GAME, 2L));
        assertEquals("You cannot manage the course with id 2", e.getMessage());
    }

    @Test
    public void checkCanLinkGameToCourse_refuses_instructor_for_a_course_with_no_owner() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(nobodysCourse));

        assertThrows(CourseManagementDeniedException.class,
                () -> courseAccessService.checkCanLinkGameToCourse(
                        currentUser("ROLE_INSTRUCTOR"), ME, GAME, 3L));
    }

    @Test
    public void checkCanLinkGameToCourse_lets_admin_link_a_game_to_a_course_with_the_same_owner() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));
        when(courseRepository.findById(3L)).thenReturn(Optional.of(nobodysCourse));
        CurrentUser admin = currentUser("ROLE_ADMIN");

        courseAccessService.checkCanLinkGameToCourse(admin, SOMEONE_ELSE, GAME, 2L);
        // a game and a course from before owners existed
        courseAccessService.checkCanLinkGameToCourse(admin, null, GAME, 3L);

        verify(userRepository, never()).findById(any());
    }

    @Test
    public void checkCanLinkGameToCourse_refuses_admin_when_the_owners_differ() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));
        ownersAre(me, someoneElse);

        GameCourseOwnerMismatchException e = assertThrows(GameCourseOwnerMismatchException.class,
                () -> courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_ADMIN"), ME, GAME, 2L));
        assertEquals("Game \"Seths Common\" is owned by Me Myself, but course THEIRS - Their Course (F26)"
                + " is owned by Someone Else." + RULE, e.getMessage());
    }

    @Test
    public void checkCanLinkGameToCourse_says_when_the_game_has_no_owner() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));
        ownersAre(someoneElse);

        GameCourseOwnerMismatchException e = assertThrows(GameCourseOwnerMismatchException.class,
                () -> courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_ADMIN"), null, GAME, 2L));
        assertEquals("Game \"Seths Common\" has no owner, but course THEIRS - Their Course (F26)"
                + " is owned by Someone Else." + RULE, e.getMessage());
    }

    @Test
    public void checkCanLinkGameToCourse_says_when_the_course_has_no_owner() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(nobodysCourse));
        ownersAre(me);

        GameCourseOwnerMismatchException e = assertThrows(GameCourseOwnerMismatchException.class,
                () -> courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_ADMIN"), ME, GAME, 3L));
        assertEquals("Game \"Seths Common\" is owned by Me Myself, but course NOBODYS - Nobody's Course (S26)"
                + " has no owner." + RULE, e.getMessage());
    }

    @Test
    public void checkCanLinkGameToCourse_names_an_owner_by_email_or_id_when_it_must() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));
        // an owner without a full name, and an owner who no longer exists
        ownersAre(User.builder().id(ME).email("me@ucsb.edu").build());
        when(userRepository.findById(SOMEONE_ELSE)).thenReturn(Optional.empty());

        GameCourseOwnerMismatchException e = assertThrows(GameCourseOwnerMismatchException.class,
                () -> courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_ADMIN"), ME, GAME, 2L));
        assertEquals("Game \"Seths Common\" is owned by me@ucsb.edu, but course THEIRS - Their Course (F26)"
                + " is owned by the user with id 8." + RULE, e.getMessage());
    }

    @Test
    public void checkCanLinkGameToCourse_reports_a_course_that_does_not_exist_to_an_admin() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> courseAccessService.checkCanLinkGameToCourse(currentUser("ROLE_ADMIN"), ME, GAME, 99L));
    }

    // Changing the owner of a game (#479)

    private static final String HOW_TO_CHANGE_IT = ", and they must have the same owner."
            + " Change the owner of the course instead, or first edit the game and set its course to No Course.";

    private Game gameInCourse(Long courseId) {
        return Game.builder().id(1L).name(GAME).courseId(courseId).ownerId(ME).build();
    }

    @Test
    public void checkCanChangeGameOwner_lets_a_game_in_no_course_have_any_owner() {
        courseAccessService.checkCanChangeGameOwner(gameInCourse(null), SOMEONE_ELSE);

        verify(courseRepository, never()).findById(any());
    }

    @Test
    public void checkCanChangeGameOwner_lets_a_game_in_a_deleted_course_have_any_owner() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        courseAccessService.checkCanChangeGameOwner(gameInCourse(99L), SOMEONE_ELSE);

        verify(courseRepository).findById(99L);
    }

    @Test
    public void checkCanChangeGameOwner_lets_a_game_have_the_owner_of_its_course() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));

        courseAccessService.checkCanChangeGameOwner(gameInCourse(2L), SOMEONE_ELSE);

        verify(courseRepository).findById(2L);
    }

    @Test
    public void checkCanChangeGameOwner_refuses_anyone_but_the_owner_of_the_course() {
        when(courseRepository.findById(2L)).thenReturn(Optional.of(theirCourse));
        ownersAre(me, someoneElse);

        GameOwnerChangeDeniedException e = assertThrows(GameOwnerChangeDeniedException.class,
                () -> courseAccessService.checkCanChangeGameOwner(gameInCourse(2L), ME));
        assertEquals("Game \"Seths Common\" is in course THEIRS - Their Course (F26),"
                + " which is owned by Someone Else" + HOW_TO_CHANGE_IT, e.getMessage());
    }

    @Test
    public void checkCanChangeGameOwner_refuses_everyone_when_the_course_has_no_owner() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(nobodysCourse));

        GameOwnerChangeDeniedException e = assertThrows(GameOwnerChangeDeniedException.class,
                () -> courseAccessService.checkCanChangeGameOwner(gameInCourse(3L), ME));
        assertEquals("Game \"Seths Common\" is in course NOBODYS - Nobody's Course (S26),"
                + " which has no owner" + HOW_TO_CHANGE_IT, e.getMessage());
    }

    @Test
    public void getCoursesUserCanManage_gives_admin_every_course() {
        when(courseRepository.findAll()).thenReturn(List.of(myCourse, theirCourse, nobodysCourse));

        assertEquals(List.of(myCourse, theirCourse, nobodysCourse),
                courseAccessService.getCoursesUserCanManage(currentUser("ROLE_ADMIN")));
    }

    @Test
    public void getCoursesUserCanManage_gives_instructor_only_their_own_courses() {
        when(courseRepository.findAll()).thenReturn(List.of(myCourse, theirCourse, nobodysCourse));

        assertEquals(List.of(myCourse),
                courseAccessService.getCoursesUserCanManage(currentUser("ROLE_INSTRUCTOR")));
    }

    @Test
    public void getCoursesUserOwns_is_the_same_for_an_admin_as_for_an_instructor() {
        when(courseRepository.findAll()).thenReturn(List.of(myCourse, theirCourse, nobodysCourse));

        assertEquals(List.of(myCourse),
                courseAccessService.getCoursesUserOwns(currentUser("ROLE_ADMIN")));
        assertEquals(List.of(myCourse),
                courseAccessService.getCoursesUserOwns(currentUser("ROLE_INSTRUCTOR")));
    }
}
