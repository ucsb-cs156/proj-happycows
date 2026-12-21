package edu.ucsb.cs156.happiercows.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.models.GameConsentBriefings;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingService;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = GameConsentBriefingsController.class)
public class GameConsentBriefingsControllerTests extends ControllerTestCase {
    private static final String URL = "/api/game/consent-briefings";

    @MockBean
    ConsentBriefingService consentBriefingService;

    // Who may manage which game is tested in GameAccessServiceTests
    @MockBean
    GameAccessService gameAccessService;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    UserRepository userRepository;

    private final Game game = Game.builder().id(12L).name("Chem Cows").build();

    private static List<MockHttpServletRequestBuilder> requests() {
        return List.of(
                delete(URL + "?gameId=12&briefingId=8").with(csrf()),
                put(URL + "/stop?gameId=12").with(csrf()),
                put(URL + "/ask?gameId=12").with(csrf()));
    }

    private void letUserManageGame() {
        when(gameRepository.findForUpdate(12L)).thenReturn(Optional.of(game));
        when(gameAccessService.canManageGame(any(), eq(game))).thenReturn(true);
    }

    @Test
    void visitors_cannot_see_the_briefings_of_a_game() throws Exception {
        mockMvc.perform(get(URL + "?gameId=12")).andExpect(status().isForbidden());
        verifyNoInteractions(consentBriefingService);
    }

    @Test
    @WithMockUser(roles = "USER")
    void players_cannot_see_the_briefings_of_a_game() throws Exception {
        mockMvc.perform(get(URL + "?gameId=12")).andExpect(status().isForbidden());
        verifyNoInteractions(consentBriefingService);
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructors_cannot_see_the_briefings_of_a_game_that_they_do_not_manage() throws Exception {
        when(gameAccessService.findGameToManage(any(), eq(12L))).thenThrow(new GameManagementDeniedException(12L));

        mockMvc.perform(get(URL + "?gameId=12")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You cannot manage the game with id 12"));
        verifyNoInteractions(consentBriefingService);
    }

    // The exact answer, so that nothing about the decisions can be added unnoticed
    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructors_see_who_has_decided_about_the_briefings_of_their_game() throws Exception {
        when(gameAccessService.findGameToManage(any(), eq(12L))).thenReturn(game);
        when(consentBriefingService.describe(game)).thenReturn(new GameConsentBriefings("Chem Cows",
                List.of(new GameConsentBriefings.Briefing(8, "Study", Instant.parse("2026-11-02T10:00:00Z"), true,
                        false, "Protocol 7", false, List.of("Ann Antelope"))),
                List.of("Pat Player")));

        mockMvc.perform(get(URL + "?gameId=12")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"gameName": "Chem Cows",
                         "briefings": [{"id": 8, "title": "Study", "attachedAt": "2026-11-02T10:00:00Z",
                                        "active": true, "betaTestMode": false, "protocolReference": "Protocol 7",
                                        "detachable": false, "decided": ["Ann Antelope"]}],
                         "notDecided": ["Pat Player"]}
                        """, true));
    }

    @Test
    void visitors_cannot_change_the_briefings_of_a_game() throws Exception {
        for (MockHttpServletRequestBuilder request : requests()) {
            mockMvc.perform(request).andExpect(status().isForbidden());
        }
        verifyNoInteractions(consentBriefingService);
    }

    @Test
    @WithMockUser(roles = "USER")
    void players_cannot_change_the_briefings_of_a_game() throws Exception {
        letUserManageGame();

        for (MockHttpServletRequestBuilder request : requests()) {
            mockMvc.perform(request).andExpect(status().isForbidden());
        }
        verifyNoInteractions(consentBriefingService);
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructors_cannot_change_the_briefings_of_a_game_that_they_do_not_manage() throws Exception {
        when(gameRepository.findForUpdate(12L)).thenReturn(Optional.of(game));

        for (MockHttpServletRequestBuilder request : requests()) {
            mockMvc.perform(request).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("You cannot manage the game with id 12"));
        }
        verifyNoInteractions(consentBriefingService);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void a_game_that_does_not_exist_is_not_found() throws Exception {
        for (MockHttpServletRequestBuilder request : requests()) {
            mockMvc.perform(request).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Game with id 12 not found"));
        }
        verifyNoInteractions(consentBriefingService);
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructors_can_detach_a_briefing_from_their_game() throws Exception {
        letUserManageGame();

        mockMvc.perform(delete(URL + "?gameId=12&briefingId=8").with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Consent briefing with id 8 detached from game with id 12"));

        verify(consentBriefingService).detach(game, 8L);
    }

    @Test
    @WithMockUser(roles = "INSTRUCTOR")
    void instructors_can_stop_their_game_from_asking_and_let_it_ask_again() throws Exception {
        letUserManageGame();

        mockMvc.perform(put(URL + "/stop?gameId=12").with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Game with id 12 has stopped asking"));
        verify(consentBriefingService).stopAsking(game);

        mockMvc.perform(put(URL + "/ask?gameId=12").with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Game with id 12 is asking again"));
        verify(consentBriefingService).askAgain(game);
    }
}
