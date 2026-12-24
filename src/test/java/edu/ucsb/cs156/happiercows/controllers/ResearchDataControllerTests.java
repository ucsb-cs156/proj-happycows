package edu.ucsb.cs156.happiercows.controllers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.errors.ResearchDataRefusedException;
import edu.ucsb.cs156.happiercows.models.ResearchDataFileInfo;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.ResearchDataService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = ResearchDataController.class)
public class ResearchDataControllerTests extends ControllerTestCase {
    @MockBean
    ResearchDataService researchDataService;

    @MockBean
    UserRepository userRepository;

    private final byte[] zip = {80, 75, 3, 4};

    private void expectRefused() throws Exception {
        mockMvc.perform(get("/api/admin/research-data/files").param("gameId", "12"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/research-data/left-out").param("gameId", "12"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/research-data/file").with(csrf())
                        .param("gameId", "12").param("madeFor", "Research team").param("gradesFinal", "true"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/research-data/names").with(csrf())
                        .param("gameId", "12").param("madeFor", "Homework linker").param("gradesFinal", "true"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(researchDataService);
    }

    @Test
    public void nobody_gets_research_data_without_logging_in() throws Exception {
        expectRefused();
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void players_get_no_research_data() throws Exception {
        expectRefused();
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void instructors_get_no_research_data_for_their_own_games_either() throws Exception {
        expectRefused();
    }

    @WithMockUser(roles = {"USER", "ADMIN"})
    @Test
    public void an_admin_lists_the_files_of_a_game() throws Exception {
        when(researchDataService.listFiles(12L)).thenReturn(List.of(new ResearchDataFileInfo(
                30L, Instant.parse("2026-12-18T18:00:00Z"), "Ada Admin", "Research team", false, false, 1),
                new ResearchDataFileInfo(
                31L, Instant.parse("2026-12-18T18:05:00Z"), "Ada Admin", "Homework linker", true, true, 0)));

        mockMvc.perform(get("/api/admin/research-data/files").param("gameId", "12"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": 30, "madeAt": "2026-12-18T18:00:00Z", "madeBy": "Ada Admin", "madeFor": "Research team",
                          "testData": false, "namesList": false, "playersWhoChangedToNo": 1},
                         {"id": 31, "madeAt": "2026-12-18T18:05:00Z", "madeBy": "Ada Admin", "madeFor": "Homework linker",
                          "testData": true, "namesList": true, "playersWhoChangedToNo": 0}]
                        """, true));
    }

    @WithMockUser(roles = {"USER", "ADMIN"})
    @Test
    public void an_admin_sees_how_many_players_are_left_out() throws Exception {
        when(researchDataService.countLeftOut(12L)).thenReturn(3);

        mockMvc.perform(get("/api/admin/research-data/left-out").param("gameId", "12"))
                .andExpect(status().isOk())
                .andExpect(content().json("3", true));
    }

    @WithMockUser(roles = {"USER", "ADMIN"})
    @Test
    public void an_admin_downloads_a_file_for_a_research_team() throws Exception {
        when(researchDataService.makeFile(
                        eq(currentUserService.getUser()), eq(12L), eq("Research team"), eq(true), any()))
                .thenReturn(new ResearchDataService.Download("happycows-research-data-game-12-2026-12-18.zip", zip));
        Instant before = Instant.now();

        MvcResult result = mockMvc.perform(post("/api/admin/research-data/file").with(csrf())
                        .param("gameId", "12").param("madeFor", "Research team").param("gradesFinal", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/zip"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=happycows-research-data-game-12-2026-12-18.zip"))
                .andReturn();

        assertArrayEquals(zip, result.getResponse().getContentAsByteArray());
        // made at the time of the request
        ArgumentCaptor<Instant> now = ArgumentCaptor.forClass(Instant.class);
        verify(researchDataService).makeFile(any(), eq(12L), eq("Research team"), eq(true), now.capture());
        assertFalse(now.getValue().isBefore(before));
        assertFalse(now.getValue().isAfter(Instant.now()));
    }

    @WithMockUser(roles = {"USER", "ADMIN"})
    @Test
    public void an_admin_downloads_the_list_of_names_and_participant_numbers() throws Exception {
        byte[] csv = "participant,name,email,student_id\r\n12101,Chris Gaucho,cgaucho@ucsb.edu,1234567\r\n"
                .getBytes(StandardCharsets.UTF_8);
        when(researchDataService.makeNamesList(
                        eq(currentUserService.getUser()), eq(12L), eq("Homework linker"), eq(true), any()))
                .thenReturn(new ResearchDataService.Download(
                        "happycows-names-and-participant-numbers-game-12-2026-12-18.csv", csv));
        Instant before = Instant.now();

        MvcResult result = mockMvc.perform(post("/api/admin/research-data/names").with(csrf())
                        .param("gameId", "12").param("madeFor", "Homework linker").param("gradesFinal", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=happycows-names-and-participant-numbers-game-12-2026-12-18.csv"))
                .andReturn();

        assertArrayEquals(csv, result.getResponse().getContentAsByteArray());
        // made at the time of the request
        ArgumentCaptor<Instant> now = ArgumentCaptor.forClass(Instant.class);
        verify(researchDataService).makeNamesList(any(), eq(12L), eq("Homework linker"), eq(true), now.capture());
        assertFalse(now.getValue().isBefore(before));
        assertFalse(now.getValue().isAfter(Instant.now()));
    }

    @WithMockUser(roles = {"USER", "ADMIN"})
    @Test
    public void says_why_a_list_of_names_cannot_be_made_yet() throws Exception {
        when(researchDataService.makeNamesList(any(), eq(12L), any(), eq(false), any()))
                .thenThrow(new ResearchDataRefusedException("Confirm that the grades for game \"Chem Cows\" are final."));

        mockMvc.perform(post("/api/admin/research-data/names").with(csrf())
                        .param("gameId", "12").param("madeFor", "Homework linker").param("gradesFinal", "false"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"type": "ResearchDataRefusedException",
                         "message": "Confirm that the grades for game \\"Chem Cows\\" are final."}
                        """, true));
    }

    @WithMockUser(roles = {"USER", "ADMIN"})
    @Test
    public void says_why_a_file_cannot_be_made_yet() throws Exception {
        when(researchDataService.makeFile(any(), eq(12L), any(), eq(false), any()))
                .thenThrow(new ResearchDataRefusedException("Confirm that the grades for game \"Chem Cows\" are final."));

        MvcResult result = mockMvc.perform(post("/api/admin/research-data/file").with(csrf())
                        .param("gameId", "12").param("madeFor", "Research team").param("gradesFinal", "false"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"type": "ResearchDataRefusedException",
                         "message": "Confirm that the grades for game \\"Chem Cows\\" are final."}
                        """, true))
                .andReturn();

        assertTrue(result.getResponse().getContentType().startsWith("application/json"));
    }
}
