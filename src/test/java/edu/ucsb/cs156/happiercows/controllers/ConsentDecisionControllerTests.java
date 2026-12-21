package edu.ucsb.cs156.happiercows.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.documents.DocumentFormat;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingChangedException;
import edu.ucsb.cs156.happiercows.errors.ConsentDecisionRefusedException;
import edu.ucsb.cs156.happiercows.models.ConsentDecisionParams;
import edu.ucsb.cs156.happiercows.models.MyConsentDecision;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingFileService;
import edu.ucsb.cs156.happiercows.services.ConsentDecisionService;

@WebMvcTest(controllers = ConsentDecisionController.class)
public class ConsentDecisionControllerTests extends ControllerTestCase {
    @MockBean
    ConsentDecisionService consentDecisionService;

    @MockBean
    ConsentBriefingFileService consentBriefingFileService;

    @MockBean
    UserRepository userRepository;

    private final ConsentDecisionParams params = ConsentDecisionParams.builder()
            .gameId(2L).consentBriefingId(7L).agreed(true).fullName("Fake User").build();

    private MyConsentDecision decision() {
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setId(7L);
        briefing.setOwnerId(3L);
        briefing.setCreatedAt(Instant.parse("2026-11-01T10:00:00Z"));
        return new MyConsentDecision(11L, 2L, "Chem Cows", briefing, true, "Fake User",
                Instant.parse("2026-12-01T10:00:00Z"));
    }

    private static final String DECISION_JSON = """
            {"id": 11, "gameId": 2, "gameName": "Chem Cows", "agreed": true, "fullName": "Fake User",
             "decidedAt": "2026-12-01T10:00:00Z", "consentBriefing": {"id": 7, "ownerId": 3}}
            """;

    private static final String BRIEFING_FILE =
            "/api/consent-decisions/briefing-file?gameId=2&consentBriefingId=7&format=DOCX";

    @WithMockUser(roles = {"USER"})
    @Test
    public void a_player_downloads_a_briefing_that_they_may_read() throws Exception {
        ConsentBriefing briefing = new ConsentBriefing();
        when(consentDecisionService.findBriefing(currentUserService.getUser(), 2L, 7L)).thenReturn(briefing);
        when(consentBriefingFileService.forPlayer(briefing, DocumentFormat.DOCX))
                .thenReturn(ResponseEntity.ok("a copy".getBytes()));

        mockMvc.perform(get(BRIEFING_FILE)).andExpect(status().isOk()).andExpect(content().string("a copy"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void a_player_cannot_download_another_briefing() throws Exception {
        when(consentDecisionService.findBriefing(any(), anyLong(), anyLong()))
                .thenThrow(new ConsentBriefingChangedException("Chem Cows", false));

        mockMvc.perform(get(BRIEFING_FILE)).andExpect(status().isConflict());
        verifyNoInteractions(consentBriefingFileService);
    }

    @Test
    public void nobody_can_record_or_see_decisions_without_logging_in() throws Exception {
        mockMvc.perform(post("/api/consent-decisions").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(params)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/consent-decisions/mine")).andExpect(status().isForbidden());
        mockMvc.perform(get(BRIEFING_FILE)).andExpect(status().isForbidden());

        verifyNoInteractions(consentDecisionService, consentBriefingFileService);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void a_player_records_a_decision_for_themselves() throws Exception {
        when(consentDecisionService.record(currentUserService.getUser(), params)).thenReturn(decision());

        mockMvc.perform(post("/api/consent-decisions").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(params)))
                .andExpect(status().isOk())
                .andExpect(content().json(DECISION_JSON));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void a_player_sees_why_a_decision_was_refused() throws Exception {
        when(consentDecisionService.record(any(), any()))
                .thenThrow(new ConsentDecisionRefusedException("Type your full name to sign your decision."));

        var response = mockMvc.perform(post("/api/consent-decisions").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(params)))
                .andExpect(status().isBadRequest()).andReturn();

        assertEquals(Map.of("type", "ConsentDecisionRefusedException",
                "message", "Type your full name to sign your decision."), responseToJson(response));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void a_player_is_told_when_the_briefing_changed_while_they_were_reading() throws Exception {
        ConsentBriefingChangedException changed = new ConsentBriefingChangedException("Chem Cows", false);
        when(consentDecisionService.record(any(), any())).thenThrow(changed);

        var response = mockMvc.perform(post("/api/consent-decisions").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(params)))
                .andExpect(status().isConflict()).andReturn();

        assertEquals(Map.of("type", "ConsentBriefingChangedException", "message", changed.getMessage()),
                responseToJson(response));
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void anyone_gets_only_their_own_decisions() throws Exception {
        User me = currentUserService.getUser();
        when(consentDecisionService.findMine(me)).thenReturn(List.of(decision()));

        // there is no way to ask for somebody else's
        mockMvc.perform(get("/api/consent-decisions/mine?userId=5"))
                .andExpect(status().isOk())
                .andExpect(content().json("[" + DECISION_JSON + "]"));
        verify(consentDecisionService).findMine(me);
    }
}
