package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Staff;
import edu.ucsb.cs156.happiercows.models.StaffDTO;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.StaffRepository;
import edu.ucsb.cs156.happiercows.repositories.StudentRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.CourseAccessService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.http.MediaType;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = StaffController.class)
@Import(CourseAccessService.class)
public class StaffControllerTests extends ControllerTestCase {
    @MockBean
    StaffRepository staffRepository;

    @MockBean
    UserRepository userRepository;

    // for CourseAccessService, which decides who may manage a course
    @MockBean
    CourseRepository courseRepository;

    @MockBean
    StudentRepository studentRepository;

    // Logged out users
    @Test
    public void logged_out_users_cannot_get_all() throws Exception {
        mockMvc.perform(get("/api/staff/all"))
                .andExpect(status().is(403));
    }

    @Test
    public void logged_out_users_cannot_get_by_course() throws Exception {
        mockMvc.perform(get("/api/staff/course/1"))
                .andExpect(status().is(403));
    }

    @Test
    public void logged_out_users_cannot_get_by_id() throws Exception {
        mockMvc.perform(get("/api/staff/1"))
                .andExpect(status().is(403));
    }

    @Test
    public void logged_out_users_cannot_post() throws Exception {
        StaffDTO staffDTO = StaffDTO.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        mockMvc.perform(post("/api/staff")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTO)))
                .andExpect(status().is(403));
    }

    // Regular users cannot access

    @WithMockUser(roles = { "USER" })
    @Test
    public void logged_in_regular_user_cannot_get_all_staff() throws Exception {
        mockMvc.perform(get("/api/staff/all"))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = { "USER" })
    @Test
    public void logged_in_regular_user_cannot_get_staff_by_id() throws Exception {
        mockMvc.perform(get("/api/staff/1"))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = { "USER" })
    @Test
    public void logged_in_regular_user_cannot_post_staff() throws Exception {
        StaffDTO staffDTO = StaffDTO.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        mockMvc.perform(post("/api/staff")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTO)))
                .andExpect(status().is(403));
    }

    // Admin positive tests

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_get_all_staff() throws Exception {
        Staff s1 = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        Staff s2 = Staff.builder()
                .lastName("Lee")
                .firstMiddleName("Alex")
                .email("alexlee@ucsb.edu")
                .courseId(1L)
                .build();

        ArrayList<Staff> expectedStaff = new ArrayList<>();
        expectedStaff.add(s1);
        expectedStaff.add(s2);

        when(staffRepository.findAll()).thenReturn(expectedStaff);

        MvcResult response = mockMvc.perform(get("/api/staff/all"))
                .andExpect(status().isOk()).andReturn();

        verify(staffRepository, times(1)).findAll();
        String expectedJson = mapper.writeValueAsString(expectedStaff);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_get_staff_for_a_course() throws Exception {
        Staff s1 = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        ArrayList<Staff> expectedStaff = new ArrayList<>();
        expectedStaff.add(s1);

        when(staffRepository.findByCourseId(1L)).thenReturn(expectedStaff);

        MvcResult response = mockMvc.perform(get("/api/staff/course/1"))
                .andExpect(status().isOk()).andReturn();

        verify(staffRepository, times(1)).findByCourseId(1L);
        String expectedJson = mapper.writeValueAsString(expectedStaff);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_get_staff_by_id() throws Exception {
        Staff staff = Staff.builder()
                .id(7L)
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        when(staffRepository.findById(7L)).thenReturn(Optional.of(staff));

        MvcResult response = mockMvc.perform(get("/api/staff/7"))
                .andExpect(status().isOk()).andReturn();

        verify(staffRepository, times(1)).findById(7L);
        String expectedJson = mapper.writeValueAsString(staff);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_cannot_get_staff_when_it_does_not_exist() throws Exception {
        when(staffRepository.findById(7L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/staff/7"))
                .andExpect(status().isNotFound());

        verify(staffRepository, times(1)).findById(7L);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_post_new_staff() throws Exception {
        StaffDTO staffDTO = StaffDTO.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        Staff staff = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        Staff savedStaff = Staff.builder()
                .id(123L)
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        when(staffRepository.save(staff)).thenReturn(savedStaff);

        MvcResult response = mockMvc.perform(post("/api/staff")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTO)))
                .andExpect(status().isOk()).andReturn();

        verify(staffRepository, times(1)).save(staff);
        String expectedJson = mapper.writeValueAsString(savedStaff);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_posting_a_new_staff_member_with_umail_email_has_it_canonicalized() throws Exception {
        StaffDTO staffDTO = StaffDTO.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@umail.ucsb.edu")
                .courseId(1L)
                .build();

        Staff expectedToBeSaved = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        when(staffRepository.save(expectedToBeSaved)).thenReturn(expectedToBeSaved);

        mockMvc.perform(post("/api/staff")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTO)))
                .andExpect(status().isOk());

        verify(staffRepository, times(1)).save(expectedToBeSaved);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_delete_a_staff_member() throws Exception {
        Staff staff1 = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        when(staffRepository.findById(eq(15L))).thenReturn(Optional.of(staff1));

        MvcResult response = mockMvc
                .perform(delete("/api/staff/15").with(csrf()))
                .andExpect(status().isOk())
                .andReturn();

        verify(staffRepository, times(1)).findById(15L);
        verify(staffRepository, times(1)).delete(any());

        Map<String, Object> json = responseToJson(response);
        assertEquals("Staff with id 15 deleted", json.get("message"));
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_tries_to_delete_non_existant_staff_and_gets_right_error_message() throws Exception {
        when(staffRepository.findById(eq(15L))).thenReturn(Optional.empty());

        MvcResult response = mockMvc
                .perform(delete("/api/staff/15").with(csrf()))
                .andExpect(status().isNotFound())
                .andReturn();

        verify(staffRepository, times(1)).findById(15L);
        Map<String, Object> json = responseToJson(response);
        assertEquals("Staff with id 15 not found", json.get("message"));
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_edit_an_existing_staff_member() throws Exception {
        Staff staffOrig = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        StaffDTO staffEditedDTO = StaffDTO.builder()
                .lastName("Smithson")
                .firstMiddleName("Jordy")
                .email("jordysmithson@ucsb.edu")
                .courseId(2L)
                .build();

        Staff staffEdited = Staff.builder()
                .lastName("Smithson")
                .firstMiddleName("Jordy")
                .email("jordysmithson@ucsb.edu")
                .courseId(2L)
                .build();

        String requestBody = mapper.writeValueAsString(staffEditedDTO);

        when(staffRepository.findById(eq(67L))).thenReturn(Optional.of(staffOrig));

        MvcResult response = mockMvc
                .perform(
                        put("/api/staff/67")
                                .contentType(MediaType.APPLICATION_JSON)
                                .characterEncoding("utf-8")
                                .content(requestBody)
                                .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();

        verify(staffRepository, times(1)).findById(67L);
        verify(staffRepository, times(1)).save(staffEdited);
        String responseString = response.getResponse().getContentAsString();
        String expectedJson = mapper.writeValueAsString(staffEdited);
        assertEquals(expectedJson, responseString);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_editing_a_staff_member_with_umail_email_has_it_canonicalized() throws Exception {
        Staff staffOrig = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        StaffDTO staffEditedDTO = StaffDTO.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@umail.ucsb.edu")
                .courseId(1L)
                .build();

        Staff staffEdited = Staff.builder()
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(1L)
                .build();

        when(staffRepository.findById(eq(67L))).thenReturn(Optional.of(staffOrig));

        mockMvc.perform(
                        put("/api/staff/67")
                                .contentType(MediaType.APPLICATION_JSON)
                                .characterEncoding("utf-8")
                                .content(mapper.writeValueAsString(staffEditedDTO))
                                .with(csrf()))
                .andExpect(status().isOk());

        verify(staffRepository, times(1)).save(staffEdited);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_cannot_edit_staff_that_does_not_exist() throws Exception {
        StaffDTO staffEditedDTO = StaffDTO.builder()
                .lastName("Smithson")
                .firstMiddleName("Jordy")
                .email("jordysmithson@ucsb.edu")
                .courseId(2L)
                .build();

        String requestBody = mapper.writeValueAsString(staffEditedDTO);

        when(staffRepository.findById(eq(67L))).thenReturn(Optional.empty());

        MvcResult response = mockMvc
                .perform(
                        put("/api/staff/67")
                                .contentType(MediaType.APPLICATION_JSON)
                                .characterEncoding("utf-8")
                                .content(requestBody)
                                .with(csrf()))
                .andExpect(status().isNotFound())
                .andReturn();

        verify(staffRepository, times(1)).findById(67L);
        Map<String, Object> json = responseToJson(response);
        assertEquals("Staff with id 67 not found", json.get("message"));
    }

    // CSV upload tests

    @Test
    public void logged_out_users_cannot_upload_csv() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", "lastName,firstMiddleName,email\n".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = { "USER" })
    @Test
    public void regular_users_cannot_upload_csv() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", "lastName,firstMiddleName,email\n".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_upload_staff_csv() throws Exception {
        String csv = "lastName,firstMiddleName,email\n"
                + "Smith,Jordan,jordansmith@ucsb.edu\n"
                + "Lee,Alex,alexlee@ucsb.edu\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(staffRepository.findByCourseIdAndEmail(eq(1L), any())).thenReturn(new ArrayList<>());

        MvcResult response = mockMvc
                .perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isOk())
                .andReturn();

        verify(staffRepository, times(2)).save(any());
        Map<String, Object> json = responseToJson(response);
        assertEquals(2, json.get("created"));
        assertEquals(List.of(), json.get("skippedEmails"));
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_upload_staff_csv_with_umail_emails_and_they_are_canonicalized() throws Exception {
        String csv = "lastName,firstMiddleName,email\n"
                + "Smith,Jordan,jordansmith@umail.ucsb.edu\n"
                + "Lee,Alex,alexlee@umail.ucsb.edu\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(staffRepository.findByCourseIdAndEmail(eq(1L), any())).thenReturn(new ArrayList<>());

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isOk());

        ArgumentCaptor<Staff> captor = ArgumentCaptor.forClass(Staff.class);
        verify(staffRepository, times(2)).save(captor.capture());
        assertEquals(
                List.of("jordansmith@ucsb.edu", "alexlee@ucsb.edu"),
                captor.getAllValues().stream().map(Staff::getEmail).toList());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void duplicate_emails_are_skipped_not_saved() throws Exception {
        String csv = "lastName,firstMiddleName,email\nSmith,Jordan,jordansmith@ucsb.edu\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        Staff existing = Staff.builder().email("jordansmith@ucsb.edu").courseId(1L).build();
        List<Staff> existingList = new ArrayList<>();
        existingList.add(existing);
        when(staffRepository.findByCourseIdAndEmail(1L, "jordansmith@ucsb.edu")).thenReturn(existingList);

        MvcResult response = mockMvc
                .perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isOk())
                .andReturn();

        verify(staffRepository, times(0)).save(any());
        Map<String, Object> json = responseToJson(response);
        assertEquals(0, json.get("created"));
        assertEquals(List.of("jordansmith@ucsb.edu"), json.get("skippedEmails"));
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void empty_csv_file_is_rejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", "".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void unrecognized_header_format_is_rejected() throws Exception {
        String csv = "not,a,format\nfoo,bar,baz\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void wrong_header_count_is_rejected() throws Exception {
        String csv = "lastName,firstMiddleName,email,extra\nfoo,bar,baz,qux\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void malformed_row_with_too_few_columns_is_rejected() throws Exception {
        String csv = "lastName,firstMiddleName,email\nSmith,Jordan\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void malformed_row_with_too_many_columns_is_rejected() throws Exception {
        String csv = "lastName,firstMiddleName,email\nSmith,Jordan,jordansmith@ucsb.edu,extra\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "1").with(csrf()))
                .andExpect(status().isBadRequest());
    }

    // Instructors (issue #437). The mock user has id 1, so they own MY_COURSE.

    private static final long MY_COURSE = 10L;
    private static final long THEIR_COURSE = 20L;

    private void setUpCourses() {
        when(courseRepository.findById(MY_COURSE))
                .thenReturn(Optional.of(Course.builder().id(MY_COURSE).ownerId(1L).build()));
        when(courseRepository.findById(THEIR_COURSE))
                .thenReturn(Optional.of(Course.builder().id(THEIR_COURSE).ownerId(2L).build()));
    }

    private Staff staffIn(long courseId) {
        return Staff.builder()
                .id(67L)
                .lastName("Smith")
                .firstMiddleName("Jordan")
                .email("jordansmith@ucsb.edu")
                .courseId(courseId)
                .build();
    }

    private StaffDTO staffDTOIn(Long courseId) {
        return StaffDTO.builder()
                .lastName("Smithson")
                .firstMiddleName("Jordy")
                .email("jordysmithson@ucsb.edu")
                .courseId(courseId)
                .build();
    }

    private void assertRefused(MvcResult response, String message) throws Exception {
        Map<String, Object> json = responseToJson(response);
        assertEquals("CourseManagementDeniedException", json.get("type"));
        assertEquals(message, json.get("message"));
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_get_all_staff() throws Exception {
        mockMvc.perform(get("/api/staff/all"))
                .andExpect(status().is(403));
        verify(staffRepository, never()).findAll();
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_get_staff_for_their_own_course() throws Exception {
        setUpCourses();
        when(staffRepository.findByCourseId(MY_COURSE)).thenReturn(List.of(staffIn(MY_COURSE)));

        MvcResult response = mockMvc.perform(get("/api/staff/course/10"))
                .andExpect(status().isOk()).andReturn();

        assertEquals(mapper.writeValueAsString(List.of(staffIn(MY_COURSE))),
                response.getResponse().getContentAsString());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_get_staff_for_someone_elses_course() throws Exception {
        setUpCourses();

        MvcResult response = mockMvc.perform(get("/api/staff/course/20"))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "You cannot manage the course with id 20");
        verify(staffRepository, never()).findByCourseId(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_get_a_staff_member_in_their_own_course() throws Exception {
        setUpCourses();
        when(staffRepository.findById(67L)).thenReturn(Optional.of(staffIn(MY_COURSE)));

        MvcResult response = mockMvc.perform(get("/api/staff/67"))
                .andExpect(status().isOk()).andReturn();

        assertEquals(mapper.writeValueAsString(staffIn(MY_COURSE)), response.getResponse().getContentAsString());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_get_a_staff_member_in_someone_elses_course() throws Exception {
        setUpCourses();
        when(staffRepository.findById(67L)).thenReturn(Optional.of(staffIn(THEIR_COURSE)));

        MvcResult response = mockMvc.perform(get("/api/staff/67"))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "You cannot manage the course with id 20");
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_add_a_staff_member_to_their_own_course() throws Exception {
        setUpCourses();
        StaffDTO dto = staffDTOIn(MY_COURSE);
        when(staffRepository.save(dto.toStaff())).thenReturn(dto.toStaff());

        mockMvc.perform(post("/api/staff")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(dto)))
                .andExpect(status().isOk());

        verify(staffRepository, times(1)).save(dto.toStaff());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_add_a_staff_member_to_someone_elses_course() throws Exception {
        setUpCourses();

        MvcResult response = mockMvc.perform(post("/api/staff")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTOIn(THEIR_COURSE))))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "You cannot manage the course with id 20");
        verify(staffRepository, never()).save(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_add_a_staff_member_who_is_in_no_course() throws Exception {
        MvcResult response = mockMvc.perform(post("/api/staff")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTOIn(null))))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "Only an admin can manage students or staff who are not in a course");
        verify(staffRepository, never()).save(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_edit_a_staff_member_in_their_own_course() throws Exception {
        setUpCourses();
        when(staffRepository.findById(67L)).thenReturn(Optional.of(staffIn(MY_COURSE)));

        mockMvc.perform(put("/api/staff/67")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTOIn(MY_COURSE))))
                .andExpect(status().isOk());

        Staff expected = staffDTOIn(MY_COURSE).toStaff();
        expected.setId(67L);
        verify(staffRepository, times(1)).save(expected);
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_edit_a_staff_member_in_someone_elses_course() throws Exception {
        setUpCourses();
        when(staffRepository.findById(67L)).thenReturn(Optional.of(staffIn(THEIR_COURSE)));

        // even to move them into the instructor's own course
        MvcResult response = mockMvc.perform(put("/api/staff/67")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTOIn(MY_COURSE))))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "You cannot manage the course with id 20");
        verify(staffRepository, never()).save(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_move_a_staff_member_into_someone_elses_course() throws Exception {
        setUpCourses();
        when(staffRepository.findById(67L)).thenReturn(Optional.of(staffIn(MY_COURSE)));

        MvcResult response = mockMvc.perform(put("/api/staff/67")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(staffDTOIn(THEIR_COURSE))))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "You cannot manage the course with id 20");
        verify(staffRepository, never()).save(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_delete_a_staff_member_in_their_own_course() throws Exception {
        setUpCourses();
        when(staffRepository.findById(67L)).thenReturn(Optional.of(staffIn(MY_COURSE)));

        mockMvc.perform(delete("/api/staff/67").with(csrf()))
                .andExpect(status().isOk());

        verify(staffRepository, times(1)).delete(staffIn(MY_COURSE));
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_delete_a_staff_member_in_someone_elses_course() throws Exception {
        setUpCourses();
        when(staffRepository.findById(67L)).thenReturn(Optional.of(staffIn(THEIR_COURSE)));

        MvcResult response = mockMvc.perform(delete("/api/staff/67").with(csrf()))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "You cannot manage the course with id 20");
        verify(staffRepository, never()).delete(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_upload_staff_to_their_own_course() throws Exception {
        setUpCourses();
        String csv = "lastName,firstMiddleName,email\nSmith,Jordan,jordansmith@ucsb.edu\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        when(staffRepository.findByCourseIdAndEmail(eq(MY_COURSE), any())).thenReturn(new ArrayList<>());

        mockMvc.perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "10").with(csrf()))
                .andExpect(status().isOk());

        verify(staffRepository, times(1)).save(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_upload_staff_to_someone_elses_course() throws Exception {
        setUpCourses();
        String csv = "lastName,firstMiddleName,email\nSmith,Jordan,jordansmith@ucsb.edu\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "staff.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        MvcResult response = mockMvc
                .perform(multipart("/api/staff/upload/csv").file(file).param("courseId", "20").with(csrf()))
                .andExpect(status().isForbidden()).andReturn();

        assertRefused(response, "You cannot manage the course with id 20");
        verify(staffRepository, never()).save(any());
    }
}
