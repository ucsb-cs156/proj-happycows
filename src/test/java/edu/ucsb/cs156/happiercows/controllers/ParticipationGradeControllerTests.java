package edu.ucsb.cs156.happiercows.controllers;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.models.ParticipationGrade;
import edu.ucsb.cs156.happiercows.models.ParticipationGradeParams;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.StaffRepository;
import edu.ucsb.cs156.happiercows.repositories.StudentRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.CourseAccessService;
import edu.ucsb.cs156.happiercows.services.ParticipationGradeService;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ParticipationGradeController.class)
@Import(CourseAccessService.class)
public class ParticipationGradeControllerTests extends ControllerTestCase {

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    UserRepository userRepository;

    @MockBean
    ParticipationGradeService participationGradeService;

    // for CourseAccessService, which decides who may manage a course
    @MockBean
    CourseRepository courseRepository;

    @MockBean
    StudentRepository studentRepository;

    @MockBean
    StaffRepository staffRepository;

    private final ParticipationGrade grade1 = ParticipationGrade.builder()
            .studentId(10L)
            .perm("1111111")
            .lastName("Gaucho")
            .firstMiddleName("Chris")
            .interactedAtLeastOnce(true)
            .daysInteracted(3)
            .ownedAndCheckedInOnACow(true)
            .criterion1PointsEarned(40.0)
            .criterion2PointsEarned(24.0)
            .criterion3PointsEarned(20.0)
            .totalPointsEarned(84.0)
            .build();

    private final ParticipationGrade grade2 = ParticipationGrade.builder()
            .studentId(20L)
            .perm("2222222")
            .lastName("Delgado")
            .firstMiddleName("Jamie")
            .interactedAtLeastOnce(false)
            .daysInteracted(0)
            .ownedAndCheckedInOnACow(false)
            .criterion1PointsEarned(0.0)
            .criterion2PointsEarned(0.0)
            .criterion3PointsEarned(0.0)
            .totalPointsEarned(0.0)
            .build();

    private String queryString() {
        return queryString(1L);
    }

    private String queryString(long courseId) {
        return "courseId=" + courseId + "&startDate=2026-01-01&endDate=2026-01-10"
                + "&criterion1Weight=40&criterion2Weight=40&criterion2MinDays=5&criterion2PartialCredit=true"
                + "&criterion3Weight=20&totalPoints=100";
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_compute_grades() throws Exception {
        when(participationGradeService.computeGrades(any(ParticipationGradeParams.class)))
                .thenReturn(List.of(grade1, grade2));

        MvcResult response = mockMvc.perform(get("/api/participationgrade/compute?" + queryString()))
                .andDo(print()).andExpect(status().isOk()).andReturn();

        String responseString = response.getResponse().getContentAsString();
        List<ParticipationGrade> actual =
                objectMapper.readValue(responseString, new TypeReference<List<ParticipationGrade>>() {
                });
        assertEquals(List.of(grade1, grade2), actual);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void compute_passes_the_query_params_through_to_the_service() throws Exception {
        when(participationGradeService.computeGrades(any(ParticipationGradeParams.class)))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/participationgrade/compute?" + queryString()))
                .andExpect(status().isOk());

        ArgumentCaptor<ParticipationGradeParams> captor = ArgumentCaptor.forClass(ParticipationGradeParams.class);
        verify(participationGradeService, times(1)).computeGrades(captor.capture());

        ParticipationGradeParams params = captor.getValue();
        assertEquals(1L, params.getCourseId());
        assertEquals(LocalDate.parse("2026-01-01"), params.getStartDate());
        assertEquals(LocalDate.parse("2026-01-10"), params.getEndDate());
        assertEquals(40, params.getCriterion1Weight());
        assertEquals(40, params.getCriterion2Weight());
        assertEquals(5, params.getCriterion2MinDays());
        assertEquals(true, params.isCriterion2PartialCredit());
        assertEquals(20, params.getCriterion3Weight());
        assertEquals(100.0, params.getTotalPoints());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void admin_can_download_grades_as_csv() throws Exception {
        when(participationGradeService.computeGrades(any(ParticipationGradeParams.class)))
                .thenReturn(List.of(grade1, grade2));

        MvcResult response = mockMvc.perform(get("/api/participationgrade/download?" + queryString()))
                .andDo(print()).andExpect(status().isOk()).andReturn();

        assertEquals("application/csv", response.getResponse().getContentType());
        assertEquals(
                "attachment; filename=participationGrades00001.csv",
                response.getResponse().getHeader("Content-Disposition"));

        String expected =
                "perm,lastName,firstMiddleName,interactedAtLeastOnce,daysInteracted,ownedAndCheckedInOnACow,"
                        + "criterion1PointsEarned,criterion2PointsEarned,criterion3PointsEarned,totalPointsEarned\r\n"
                        + "1111111,Gaucho,Chris,true,3,true,40.0,24.0,20.0,84.0\r\n"
                        + "2222222,Delgado,Jamie,false,0,false,0.0,0.0,0.0,0.0\r\n";
        assertEquals(expected, response.getResponse().getContentAsString());
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void download_with_no_grades_produces_a_header_only_csv() throws Exception {
        when(participationGradeService.computeGrades(any(ParticipationGradeParams.class)))
                .thenReturn(List.of());

        MvcResult response = mockMvc.perform(get("/api/participationgrade/download?" + queryString()))
                .andExpect(status().isOk()).andReturn();

        String expected =
                "perm,lastName,firstMiddleName,interactedAtLeastOnce,daysInteracted,ownedAndCheckedInOnACow,"
                        + "criterion1PointsEarned,criterion2PointsEarned,criterion3PointsEarned,totalPointsEarned\r\n";
        assertEquals(expected, response.getResponse().getContentAsString());
    }

    // Instructors (issue #437). The mock user has id 1, so they own course 1.

    private void setUpCourses() {
        when(courseRepository.findById(1L))
                .thenReturn(Optional.of(Course.builder().id(1L).ownerId(1L).build()));
        when(courseRepository.findById(2L))
                .thenReturn(Optional.of(Course.builder().id(2L).ownerId(2L).build()));
    }

    @WithMockUser(roles = { "USER" })
    @Test
    public void regular_user_cannot_compute_grades() throws Exception {
        mockMvc.perform(get("/api/participationgrade/compute?" + queryString()))
                .andExpect(status().isForbidden());
        verify(participationGradeService, never()).computeGrades(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_compute_grades_for_their_own_course() throws Exception {
        setUpCourses();
        when(participationGradeService.computeGrades(any(ParticipationGradeParams.class)))
                .thenReturn(List.of(grade1));

        mockMvc.perform(get("/api/participationgrade/compute?" + queryString(1L)))
                .andExpect(status().isOk());

        verify(participationGradeService, times(1)).computeGrades(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_compute_grades_for_someone_elses_course() throws Exception {
        setUpCourses();

        MvcResult response = mockMvc.perform(get("/api/participationgrade/compute?" + queryString(2L)))
                .andExpect(status().isForbidden()).andReturn();

        Map<String, Object> json = responseToJson(response);
        assertEquals("You cannot manage the course with id 2", json.get("message"));
        verify(participationGradeService, never()).computeGrades(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_can_download_grades_for_their_own_course() throws Exception {
        setUpCourses();
        when(participationGradeService.computeGrades(any(ParticipationGradeParams.class)))
                .thenReturn(List.of(grade1));

        mockMvc.perform(get("/api/participationgrade/download?" + queryString(1L)))
                .andExpect(status().isOk());

        verify(participationGradeService, times(1)).computeGrades(any());
    }

    @WithMockUser(roles = { "INSTRUCTOR" })
    @Test
    public void instructor_cannot_download_grades_for_someone_elses_course() throws Exception {
        setUpCourses();

        MvcResult response = mockMvc.perform(get("/api/participationgrade/download?" + queryString(2L)))
                .andExpect(status().isForbidden()).andReturn();

        Map<String, Object> json = responseToJson(response);
        assertEquals("You cannot manage the course with id 2", json.get("message"));
        verify(participationGradeService, never()).computeGrades(any());
    }
}
