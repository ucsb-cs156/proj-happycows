package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.enums.School;
import edu.ucsb.cs156.happiercows.models.CourseDTO;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(controllers = CourseController.class)
@Import(CourseAccessService.class)
public class CourseControllerTests extends ControllerTestCase {
    @MockBean
    CourseRepository courseRepository;

    @MockBean
    UserRepository userRepository;

    // for CourseAccessService, which decides who may manage a course
    @MockBean
    StudentRepository studentRepository;

    @MockBean
    StaffRepository staffRepository;

    // Logged out users
    @Test
    public void logged_out_users_cannot_get_all() throws Exception {
        mockMvc.perform(get("/api/course/all"))
                .andExpect(status().is(403)); // logged out users can't get all
    }

    @Test
    public void logged_out_users_cannot_get_by_id() throws Exception {
        mockMvc.perform(get("/api/course/1"))
                .andExpect(status().is(403));
    }

    @Test
    public void logged_out_users_cannot_post() throws Exception {
        CourseDTO courseDTO = CourseDTO.builder()
                .code("CMPSC 156")
                .name("Advanced App Programming")
                .term("F24")
                .build();

        mockMvc.perform(post("/api/course")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(courseDTO)))
                .andExpect(status().is(403));
    }

    // Regular users positive tests

    @WithMockUser(roles = { "USER" })
    @Test
    public void logged_in_user_can_get_all_courses() throws Exception {
        // arrange

        Course advapp = Course.builder()
            .code("CMPSC 156")
            .name("Advanced App Programming")
            .term("F24")
            .build();

        Course ethics = Course.builder()
            .code("ENGR")
            .name("Ethics in Engineering")
            .term("F24")
            .build();

        ArrayList<Course> expectedCourses = new ArrayList<>();
        expectedCourses.add(advapp);
        expectedCourses.add(ethics);

        when(courseRepository.findAll()).thenReturn(expectedCourses);

        // act
        MvcResult response = mockMvc.perform(get("/api/course/all"))
                .andExpect(status().isOk()).andReturn();

        // assert

        verify(courseRepository, times(1)).findAll();
        String expectedJson = mapper.writeValueAsString(expectedCourses);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    @WithMockUser(roles = { "USER" })
    @Test
    public void logged_in_user_cannot_get_course_by_id() throws Exception {
        mockMvc.perform(get("/api/course/1"))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = { "USER" })
    @Test
    public void logged_in_user_cannot_post_course() throws Exception {
        CourseDTO courseDTO = CourseDTO.builder()
                .code("CMPSC 156")
                .name("Advanced App Programming")
                .term("F24")
                .build();

        mockMvc.perform(post("/api/course")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(courseDTO)))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_get_course_by_id() throws Exception {

        Course course = Course.builder()
            .id(7L)
            .code("CMPSC 156")
            .name("Advanced App Programming")
            .term("F24")
            .build();

        when(courseRepository.findById(7L)).thenReturn(Optional.of(course));

        MvcResult response = mockMvc.perform(get("/api/course/7"))
                .andExpect(status().isOk()).andReturn();

        verify(courseRepository, times(1)).findById(7L);
        String expectedJson = mapper.writeValueAsString(course);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_cannot_get_course_when_it_does_not_exist() throws Exception {
        when(courseRepository.findById(7L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/course/7"))
                .andExpect(status().isNotFound());

        verify(courseRepository, times(1)).findById(7L);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_post_new_course() throws Exception {

        CourseDTO courseDTO = CourseDTO.builder()
                .code("CMPSC 156")
                .name("Advanced App Programming")
                .term("F24")
                .build();

        Course course = Course.builder()
                .code("CMPSC 156")
                .name("Advanced App Programming")
                .term("F24")
                .ownerId(1L) // whoever is logged in
                .build();

        Course savedCourse = Course.builder()
                .id(123L)
                .code("CMPSC 156")
                .name("Advanced App Programming")
                .term("F24")
                .build();

        when(courseRepository.save(course)).thenReturn(savedCourse);

        MvcResult response = mockMvc.perform(post("/api/course")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(courseDTO)))
                .andExpect(status().isOk()).andReturn();

        verify(courseRepository, times(1)).save(course);
        String expectedJson = mapper.writeValueAsString(savedCourse);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }
    
    @WithMockUser(roles = {"ADMIN", "USER"})
    @Test
    public void admin_can_delete_a_course() throws Exception {
	//arrange 
	
    	Course course1 =
        	Course.builder()
            		.code("TC123")
            		.name("Test Post Course")
            		.term("s26")
            		.build();

    	when(courseRepository.findById(eq(15L))).thenReturn(Optional.of(course1));

    	// act
    	MvcResult response =
        	mockMvc
            		.perform(delete("/api/course/15").with(csrf()))
            		.andExpect(status().isOk())
            		.andReturn();

    	// assert
    	verify(courseRepository, times(1)).findById(15L);
    	verify(courseRepository, times(1)).delete(any());

    	Map<String, Object> json = responseToJson(response);
    	assertEquals("Course with id 15 deleted", json.get("message"));
   }

  @WithMockUser(roles = {"ADMIN", "USER"})
  @Test
  public void admin_tries_to_delete_non_existant_course_and_gets_right_error_message()
      throws Exception {
    	// arrange

    	when(courseRepository.findById(eq(15L))).thenReturn(Optional.empty());

    	// act
    	MvcResult response =
        	mockMvc
            		.perform(delete("/api/course/15").with(csrf()))
            		.andExpect(status().isNotFound())
            		.andReturn();

    	// assert
    	verify(courseRepository, times(1)).findById(15L);
    	Map<String, Object> json = responseToJson(response);
    	assertEquals("Course with id 15 not found", json.get("message"));
  }
  @WithMockUser(roles = {"ADMIN", "USER"})
  @Test
  public void admin_can_edit_an_existing_course() throws Exception {
    // arrange

    Course courseOrig =
	    Course.builder()
	    .code("TC123")
            .name("Test Post Course")
            .term("s26")
            .build();

    Course courseEdited =
            Course.builder()
            .code("TC1234")
            .name("Test Post Course Edit")
            .term("s27")
            .build();

    String requestBody = mapper.writeValueAsString(courseEdited);

    when(courseRepository.findById(eq(67L))).thenReturn(Optional.of(courseOrig));

    // act
    MvcResult response =
        mockMvc
            .perform(
                put("/api/course/67")
                    .contentType(MediaType.APPLICATION_JSON)
                    .characterEncoding("utf-8")
                    .content(requestBody)
                    .with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    verify(courseRepository, times(1)).findById(67L);
    verify(courseRepository, times(1))
        .save(courseEdited); // should be saved with correct user
    String responseString = response.getResponse().getContentAsString();
    assertEquals(requestBody, responseString);
  }

  @WithMockUser(roles = {"ADMIN", "USER"})
  @Test
  public void admin_cannot_edit_course_that_does_not_exist() throws Exception {
    // arrange

    Course courseEdited =
            Course.builder()
            .code("TC1234")
            .name("Test Post Course Edit")
            .term("s27")
            .build(); 

    String requestBody = mapper.writeValueAsString(courseEdited);

    when(courseRepository.findById(eq(67L))).thenReturn(Optional.empty());

    // act
    MvcResult response =
        mockMvc
            .perform(
                put("/api/course/67")
                    .contentType(MediaType.APPLICATION_JSON)
                    .characterEncoding("utf-8")
                    .content(requestBody)
                    .with(csrf()))
            .andExpect(status().isNotFound())
            .andReturn();

    // assert
    verify(courseRepository, times(1)).findById(67L);
    Map<String, Object> json = responseToJson(response);
    assertEquals("Course with id 67 not found", json.get("message"));
  }

  @Test
  public void logged_out_users_cannot_get_schools() throws Exception {
    mockMvc.perform(get("/api/course/schools"))
        .andExpect(status().is(403));
  }

  @WithMockUser(roles = { "USER" })
  @Test
  public void logged_in_user_can_get_active_schools() throws Exception {
    MvcResult response = mockMvc.perform(get("/api/course/schools"))
        .andExpect(status().isOk()).andReturn();

    List<School> expected = List.of(School.UCSB, School.OTHER);
    String expectedJson = mapper.writeValueAsString(expected);
    String responseString = response.getResponse().getContentAsString();
    assertEquals(expectedJson, responseString);

    assertTrue(School.UCSB.isActive());
    assertTrue(School.OTHER.isActive());
    assertFalse(School.CHICO_STATE.isActive());
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void admin_can_post_new_course_with_school() throws Exception {

    CourseDTO courseDTO = CourseDTO.builder()
            .code("CMPSC 156")
            .name("Advanced App Programming")
            .term("F24")
            .school(School.UCSB)
            .build();

    Course course = Course.builder()
            .code("CMPSC 156")
            .name("Advanced App Programming")
            .term("F24")
            .school(School.UCSB)
            .ownerId(1L) // whoever is logged in
            .build();

    Course savedCourse = Course.builder()
            .id(123L)
            .code("CMPSC 156")
            .name("Advanced App Programming")
            .term("F24")
            .school(School.UCSB)
            .build();

    when(courseRepository.save(course)).thenReturn(savedCourse);

    MvcResult response = mockMvc.perform(post("/api/course")
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(courseDTO)))
            .andExpect(status().isOk()).andReturn();

    verify(courseRepository, times(1)).save(course);
    String expectedJson = mapper.writeValueAsString(savedCourse);
    String responseString = response.getResponse().getContentAsString();
    assertEquals(expectedJson, responseString);
  }

  @WithMockUser(roles = {"ADMIN", "USER"})
  @Test
  public void admin_can_edit_an_existing_course_school() throws Exception {
    // arrange

    Course courseOrig =
        Course.builder()
        .code("TC123")
            .name("Test Post Course")
            .term("s26")
            .school(School.OTHER)
            .build();

    Course courseEdited =
            Course.builder()
            .code("TC1234")
            .name("Test Post Course Edit")
            .term("s27")
            .school(School.UCSB)
            .build();

    String requestBody = mapper.writeValueAsString(courseEdited);

    when(courseRepository.findById(eq(67L))).thenReturn(Optional.of(courseOrig));

    // act
    MvcResult response =
        mockMvc
            .perform(
                put("/api/course/67")
                    .contentType(MediaType.APPLICATION_JSON)
                    .characterEncoding("utf-8")
                    .content(requestBody)
                    .with(csrf()))
            .andExpect(status().isOk())
            .andReturn();

    // assert
    verify(courseRepository, times(1)).findById(67L);
    verify(courseRepository, times(1)).save(courseEdited);
    String responseString = response.getResponse().getContentAsString();
    assertEquals(requestBody, responseString);
  }

  private static final String COURSE_REQUEST_WITH_AN_OWNER =
      """
      { "code": "CHEM 123", "name": "Environmental Chemistry", "term": "W27", "ownerId": 42 }
      """;

  private Course savedCourse() {
    ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
    verify(courseRepository).save(captor.capture());
    assertEquals("CHEM 123", captor.getValue().getCode());
    return captor.getValue();
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void a_new_course_is_owned_by_its_creator_whatever_the_request_says() throws Exception {
    mockMvc.perform(post("/api/course").with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(COURSE_REQUEST_WITH_AN_OWNER))
        .andExpect(status().isOk());

    assertEquals(1L, savedCourse().getOwnerId());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void editing_a_course_does_not_change_its_owner_whatever_the_request_says() throws Exception {
    when(courseRepository.findById(7L))
        .thenReturn(Optional.of(Course.builder().id(7L).ownerId(3L).build()));

    mockMvc.perform(put("/api/course/7").with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(COURSE_REQUEST_WITH_AN_OWNER))
        .andExpect(status().isOk());

    assertEquals(3L, savedCourse().getOwnerId());
  }

  @WithMockUser(roles = {"USER"})
  @Test
  public void the_list_that_players_can_read_does_not_mention_owners() throws Exception {
    when(courseRepository.findAll())
        .thenReturn(List.of(Course.builder().id(7L).code("CHEM 123").ownerId(3L).build()));

    String response = mockMvc.perform(get("/api/course/all"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    assertTrue(response.contains("CHEM 123"));
    assertFalse(response.toLowerCase().contains("owner"));
  }

  // Instructors (issue #437). The mock user has id 1.

  private final Course myCourse =
      Course.builder().id(10L).code("MINE").name("My Course").term("W27").ownerId(1L).build();
  private final Course theirCourse =
      Course.builder().id(20L).code("THEIRS").name("Their Course").term("W27").ownerId(2L).build();
  private final Course nobodysCourse =
      Course.builder().id(30L).code("NOBODYS").name("Nobody's Course").term("W27").ownerId(null).build();

  private void setUpCourses() {
    when(courseRepository.findAll()).thenReturn(List.of(myCourse, theirCourse, nobodysCourse));
    when(courseRepository.findById(10L)).thenReturn(Optional.of(myCourse));
    when(courseRepository.findById(20L)).thenReturn(Optional.of(theirCourse));
    when(courseRepository.findById(30L)).thenReturn(Optional.of(nobodysCourse));
  }

  private void assertRefused(MvcResult response, String message) throws Exception {
    Map<String, Object> json = responseToJson(response);
    assertEquals("CourseManagementDeniedException", json.get("type"));
    assertEquals(message, json.get("message"));
  }

  private static final String EDITED_COURSE =
      """
      { "code": "EDITED", "name": "Edited Course", "term": "S27" }
      """;

  @Test
  public void logged_out_users_cannot_get_managed_courses() throws Exception {
    mockMvc.perform(get("/api/course/managed"))
        .andExpect(status().is(403));
  }

  @WithMockUser(roles = {"USER"})
  @Test
  public void regular_user_cannot_get_managed_courses() throws Exception {
    mockMvc.perform(get("/api/course/managed"))
        .andExpect(status().is(403));
  }

  @WithMockUser(roles = {"USER"})
  @Test
  public void regular_user_cannot_edit_or_delete_a_course() throws Exception {
    setUpCourses();

    mockMvc.perform(put("/api/course/10").with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(EDITED_COURSE))
        .andExpect(status().is(403));
    mockMvc.perform(delete("/api/course/10").with(csrf()))
        .andExpect(status().is(403));

    verify(courseRepository, never()).save(any());
    verify(courseRepository, never()).delete(any());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_gets_every_course_as_managed() throws Exception {
    setUpCourses();

    String response = mockMvc.perform(get("/api/course/managed"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    assertEquals(mapper.writeValueAsString(List.of(myCourse, theirCourse, nobodysCourse)), response);
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_ask_for_only_the_courses_that_they_own() throws Exception {
    setUpCourses();

    String response = mockMvc.perform(get("/api/course/managed?ownOnly=true"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    assertEquals(mapper.writeValueAsString(List.of(myCourse)), response);
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_gets_only_their_own_courses_as_managed() throws Exception {
    setUpCourses();

    String response = mockMvc.perform(get("/api/course/managed"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    assertEquals(mapper.writeValueAsString(List.of(myCourse)), response);
    assertFalse(response.toLowerCase().contains("owner"));
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_can_get_their_own_course() throws Exception {
    setUpCourses();

    String response = mockMvc.perform(get("/api/course/10"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    assertEquals(mapper.writeValueAsString(myCourse), response);
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_cannot_get_someone_elses_course() throws Exception {
    setUpCourses();

    MvcResult response = mockMvc.perform(get("/api/course/20"))
        .andExpect(status().isForbidden()).andReturn();

    assertRefused(response, "You cannot manage the course with id 20");
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_cannot_get_a_course_with_no_owner() throws Exception {
    setUpCourses();

    MvcResult response = mockMvc.perform(get("/api/course/30"))
        .andExpect(status().isForbidden()).andReturn();

    assertRefused(response, "You cannot manage the course with id 30");
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_can_create_a_course_and_owns_it() throws Exception {
    mockMvc.perform(post("/api/course").with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(COURSE_REQUEST_WITH_AN_OWNER))
        .andExpect(status().isOk());

    assertEquals(1L, savedCourse().getOwnerId());
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_can_edit_their_own_course() throws Exception {
    setUpCourses();

    mockMvc.perform(put("/api/course/10").with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(EDITED_COURSE))
        .andExpect(status().isOk());

    Course expected =
        Course.builder().id(10L).code("EDITED").name("Edited Course").term("S27").ownerId(1L).build();
    verify(courseRepository, times(1)).save(expected);
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_cannot_edit_someone_elses_course() throws Exception {
    setUpCourses();

    MvcResult response = mockMvc.perform(put("/api/course/20").with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(EDITED_COURSE))
        .andExpect(status().isForbidden()).andReturn();

    assertRefused(response, "You cannot manage the course with id 20");
    verify(courseRepository, never()).save(any());
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_can_delete_their_own_course() throws Exception {
    setUpCourses();

    mockMvc.perform(delete("/api/course/10").with(csrf()))
        .andExpect(status().isOk());

    verify(courseRepository, times(1)).delete(myCourse);
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_cannot_delete_someone_elses_course() throws Exception {
    setUpCourses();

    MvcResult response = mockMvc.perform(delete("/api/course/20").with(csrf()))
        .andExpect(status().isForbidden()).andReturn();

    assertRefused(response, "You cannot manage the course with id 20");
    verify(courseRepository, never()).delete(any());
  }

  @WithMockUser(roles = {"INSTRUCTOR"})
  @Test
  public void instructor_cannot_delete_a_course_with_no_owner() throws Exception {
    setUpCourses();

    MvcResult response = mockMvc.perform(delete("/api/course/30").with(csrf()))
        .andExpect(status().isForbidden()).andReturn();

    assertRefused(response, "You cannot manage the course with id 30");
    verify(courseRepository, never()).delete(any());
  }
}
