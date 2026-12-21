package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.documents.DocumentFormat;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingFileService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ConsentBriefingController.class)
public class ConsentBriefingControllerTests extends ControllerTestCase {
    @MockBean
    ConsentBriefingRepository repository;
    @MockBean
    ConsentBriefingFileService fileService;
    @MockBean
    UserRepository userRepository;

    private ConsentBriefing briefing(long owner, boolean locked) {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setId(7);
        briefing.setOwnerId(owner);
        briefing.setGameId(locked ? 12L : null);
        return briefing;
    }

    @Test
    void loggedOutCannotList() throws Exception {
        mockMvc.perform(get("/api/consent-briefings")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    void playersCannotListOrRead() throws Exception {
        mockMvc.perform(get("/api/consent-briefings")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/consent-briefings/7")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructorListsOnlyOwnAndCannotAccessOthers() throws Exception {
        when(repository.findByOwnerId(1L)).thenReturn(List.of(briefing(1, false)));
        when(repository.findById(7L)).thenReturn(Optional.of(briefing(2, false)));
        when(repository.findForUpdate(7L)).thenReturn(Optional.of(briefing(2, false)));
        mockMvc.perform(get("/api/consent-briefings")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ownerId").value(1));
        mockMvc.perform(get("/api/consent-briefings/7")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/consent-briefings/7/clone").with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/consent-briefings/7").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"New\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/consent-briefings/7").with(csrf())).andExpect(status().isForbidden());
        verify(repository, never()).save(any());
        verify(repository, never()).delete(any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminListsEveryBriefingOrOnlyTheirOwn() throws Exception {
        when(repository.findAll()).thenReturn(List.of(briefing(2, false), briefing(1, false)));
        when(repository.findByOwnerId(1L)).thenReturn(List.of(briefing(1, false)));

        mockMvc.perform(get("/api/consent-briefings")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/consent-briefings?ownOnly=true")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].ownerId").value(1));
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void createStartsInBetaAndBelongsToCaller() throws Exception {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        mockMvc.perform(post("/api/consent-briefings").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Draft\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ownerId").value(1))
                .andExpect(jsonPath("$.content.title").value("Draft"))
                .andExpect(jsonPath("$.betaTestMode").value(true)).andExpect(jsonPath("$.locked").value(false));
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void copyOfAnApprovedBriefingIsApprovedButNotLocked() throws Exception {
        ConsentBriefing original = briefing(1, true);
        original.setBetaTestMode(false);
        original.setProtocolReference("reference");
        original.getContent().setTitle("Original");
        when(repository.findById(7L)).thenReturn(Optional.of(original));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/consent-briefings/7/clone").with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(0))
                .andExpect(jsonPath("$.ownerId").value(1)).andExpect(jsonPath("$.clonedFromId").value(7))
                .andExpect(jsonPath("$.content.title").value("Original"))
                .andExpect(jsonPath("$.betaTestMode").value(false)).andExpect(jsonPath("$.locked").value(false))
                .andExpect(jsonPath("$.protocolReference").value("reference"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void copyOfABriefingInBetaTestModeIsInBetaTestModeAndBelongsToCaller() throws Exception {
        when(repository.findById(7L)).thenReturn(Optional.of(briefing(2, false)));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/consent-briefings/7/clone").with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ownerId").value(1))
                .andExpect(jsonPath("$.betaTestMode").value(true))
                .andExpect(jsonPath("$.protocolReference").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanManageOthersButCannotChangeLockedBriefing() throws Exception {
        when(repository.findAll()).thenReturn(List.of(briefing(2, true)));
        when(repository.findById(7L)).thenReturn(Optional.of(briefing(2, true)));
        when(repository.findForUpdate(7L)).thenReturn(Optional.of(briefing(2, true)));
        mockMvc.perform(get("/api/consent-briefings")).andExpect(status().isOk());
        mockMvc.perform(get("/api/consent-briefings/7")).andExpect(status().isOk());
        mockMvc.perform(put("/api/consent-briefings/7").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"New\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/consent-briefings/7/approve").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"protocolReference\":\"123\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/consent-briefings/7").with(csrf())).andExpect(status().isConflict());
        verify(repository, never()).save(any());
        verify(repository, never()).delete(any());
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructorCannotApprove() throws Exception {
        mockMvc.perform(post("/api/consent-briefings/7/approve").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"protocolReference\":\"123\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void approvalRequiresReferenceAndEditingResetsIt() throws Exception {
        ConsentBriefing briefing = briefing(2, false);
        when(repository.findForUpdate(7L)).thenReturn(Optional.of(briefing));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        mockMvc.perform(post("/api/consent-briefings/7/approve").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"protocolReference\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/consent-briefings/7/approve").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/consent-briefings/7/approve").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"protocolReference\":\"protocol\"}"))
                .andExpect(status().isBadRequest());
        var content = briefing.getContent();
        briefing.setContent(null);
        mockMvc.perform(post("/api/consent-briefings/7/approve").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"protocolReference\":\"protocol\"}"))
                .andExpect(status().isBadRequest());
        briefing.setContent(content);
        content.setTitle("Study");
        List.of(content.getElement1(), content.getElement2(), content.getElement3(), content.getElement4(),
                content.getElement5(), content.getElement6(), content.getElement7(), content.getElement8(),
                content.getElement9()).forEach(element -> element.setText("text"));
        mockMvc.perform(post("/api/consent-briefings/7/approve").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"protocolReference\":\"  protocol  \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.betaTestMode").value(false))
                .andExpect(jsonPath("$.protocolReference").value("protocol"));
        mockMvc.perform(put("/api/consent-briefings/7").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Changed\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.betaTestMode").value(true))
                .andExpect(jsonPath("$.protocolReference").doesNotExist());
        ArgumentCaptor<ConsentBriefing> captor = ArgumentCaptor.forClass(ConsentBriefing.class);
        verify(repository, times(2)).save(captor.capture());
        assertEquals("Changed", captor.getValue().getContent().getTitle());
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void ownerCanDeleteAndMissingBriefingIsNotFound() throws Exception {
        when(repository.findForUpdate(7L)).thenReturn(Optional.of(briefing(1, false)));
        mockMvc.perform(delete("/api/consent-briefings/7").with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Consent briefing with id 7 deleted"));
        verify(repository).delete(any());
        mockMvc.perform(get("/api/consent-briefings/99")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/consent-briefings/99").with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructorsDownloadOnlyTheirOwnBriefings() throws Exception {
        ConsentBriefing own = briefing(1, true);
        when(repository.findById(7L)).thenReturn(Optional.of(own));
        when(repository.findById(8L)).thenReturn(Optional.of(briefing(2, false)));
        when(fileService.forCommittee(own, DocumentFormat.PDF)).thenReturn(ResponseEntity.ok("a pdf".getBytes()));

        mockMvc.perform(get("/api/consent-briefings/7/file?format=PDF"))
                .andExpect(status().isOk()).andExpect(content().string("a pdf"));
        mockMvc.perform(get("/api/consent-briefings/8/file?format=PDF")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/consent-briefings/7/file?format=EXE")).andExpect(status().isBadRequest());
        verify(fileService, times(1)).forCommittee(any(), any());
    }

    @Test
    @WithMockUser(roles = "USER")
    void playersCannotDownloadHere() throws Exception {
        mockMvc.perform(get("/api/consent-briefings/7/file?format=PDF")).andExpect(status().isForbidden());
        verifyNoInteractions(fileService);
    }

    @Test
    void nullContentIsRejected() {
        ConsentBriefingController controller = new ConsentBriefingController(repository, fileService);
        assertThrows(ResponseStatusException.class, () -> controller.create(null));
        assertThrows(ResponseStatusException.class, () -> controller.update(7, null));
    }
}
