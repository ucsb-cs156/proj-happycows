package edu.ucsb.cs156.happiercows.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.ConsentBriefingRefusedException;
import edu.ucsb.cs156.happiercows.errors.GameOwnerChangeDeniedException;
import edu.ucsb.cs156.happiercows.models.PossibleOwner;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.CourseRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingService;
import edu.ucsb.cs156.happiercows.services.CourseAccessService;

@WebMvcTest(controllers = OwnersController.class)
public class OwnersControllerTests extends ControllerTestCase {
    private static final String CHANGE_COURSE = "/api/admin/owners/course?courseId=7";
    private static final String CHANGE_GAME = "/api/admin/owners/game?gameId=9";
    private static final String CHANGE_BRIEFING = "/api/admin/owners/briefing?briefingId=8";

    @MockBean
    CourseRepository courseRepository;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    UserRepository userRepository;

    @MockBean
    CourseAccessService courseAccessService;

    @MockBean
    ConsentBriefingRepository consentBriefingRepository;

    @MockBean
    ConsentBriefingService consentBriefingService;

    private final Course course = Course.builder().id(7L).code("CHEM 123").ownerId(3L).build();
    private final Game game = Game.builder().id(9L).name("Chem Cows").ownerId(3L).build();

    // who may use it

    @Test
    public void nobody_can_see_owners_without_logging_in() throws Exception {
        mockMvc.perform(get("/api/admin/owners")).andExpect(status().isForbidden());
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void instructors_and_players_cannot_see_owners() throws Exception {
        mockMvc.perform(get("/api/admin/owners")).andExpect(status().isForbidden());
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @ValueSource(strings = {CHANGE_COURSE, CHANGE_GAME, CHANGE_BRIEFING})
    public void instructors_and_players_cannot_change_owners(String url) throws Exception {
        mockMvc.perform(put(url + "&ownerId=5").with(csrf())).andExpect(status().isForbidden());

        verify(courseRepository, never()).save(any());
        verify(gameRepository, never()).save(any());
        verifyNoInteractions(consentBriefingService);
    }

    @WithMockUser(roles = {"ADMIN"})
    @ParameterizedTest
    @ValueSource(strings = {CHANGE_COURSE, CHANGE_GAME, CHANGE_BRIEFING, CHANGE_COURSE + "&ownerId=",
            CHANGE_GAME + "&ownerId=", CHANGE_BRIEFING + "&ownerId="})
    public void an_owner_cannot_be_removed(String url) throws Exception {
        when(courseRepository.findById(7L)).thenReturn(Optional.of(course));
        when(gameRepository.findForUpdate(9L)).thenReturn(Optional.of(game));

        mockMvc.perform(put(url).with(csrf())).andExpect(status().isBadRequest());

        verify(courseRepository, never()).save(any());
        verify(gameRepository, never()).save(any());
        verifyNoInteractions(consentBriefingService);
    }

    // seeing owners

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void an_admin_can_see_who_owns_what_and_who_can() throws Exception {
        when(courseRepository.findAll()).thenReturn(List.of(course, Course.builder().id(8L).build()));
        when(gameRepository.findAll()).thenReturn(List.of(game, Game.builder().id(10L).build()));
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setId(8L);
        briefing.setOwnerId(4L);
        when(consentBriefingRepository.findAll()).thenReturn(List.of(briefing));
        when(userRepository.findPossibleOwners()).thenReturn(List.of(
                new PossibleOwner(3L, "Ada", "ada@ucsb.edu", true),
                new PossibleOwner(4L, "Ben", "ben@ucsb.edu", false)));

        mockMvc.perform(get("/api/admin/owners"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "people": [
                            {"id": 3, "fullName": "Ada", "email": "ada@ucsb.edu", "canOwn": true},
                            {"id": 4, "fullName": "Ben", "email": "ben@ucsb.edu", "canOwn": false}
                          ],
                          "courses": {"7": 3},
                          "games": {"9": 3},
                          "briefings": {"8": 4}
                        }
                        """, true));
    }

    // changing the owner of a course

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void an_admin_can_make_an_instructor_the_owner_of_a_course() throws Exception {
        when(courseRepository.findById(7L)).thenReturn(Optional.of(course));
        when(userRepository.findById(5L))
                .thenReturn(Optional.of(User.builder().id(5L).instructor(true).build()));

        var response = mockMvc.perform(put(CHANGE_COURSE + "&ownerId=5").with(csrf()))
                .andExpect(status().isOk()).andReturn();

        assertEquals("Owner of course with id 7 changed", responseToJson(response).get("message"));
        verify(courseRepository).save(Course.builder().id(7L).code("CHEM 123").ownerId(5L).build());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void the_games_in_a_course_and_their_briefings_get_the_same_owner_as_the_course() throws Exception {
        when(courseRepository.findById(7L)).thenReturn(Optional.of(course));
        when(gameRepository.findAllByCourseIdForUpdate(7L)).thenReturn(List.of(
                Game.builder().id(9L).courseId(7L).ownerId(3L).build(),
                Game.builder().id(10L).courseId(7L).build()));
        when(userRepository.findById(5L))
                .thenReturn(Optional.of(User.builder().id(5L).instructor(true).build()));

        mockMvc.perform(put(CHANGE_COURSE + "&ownerId=5").with(csrf())).andExpect(status().isOk());

        verify(gameRepository).saveAll(List.of(
                Game.builder().id(9L).courseId(7L).ownerId(5L).build(),
                Game.builder().id(10L).courseId(7L).ownerId(5L).build()));
        verify(consentBriefingService).giveOwnerOfGame(Game.builder().id(9L).courseId(7L).ownerId(5L).build());
        verify(consentBriefingService).giveOwnerOfGame(Game.builder().id(10L).courseId(7L).ownerId(5L).build());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void a_player_cannot_be_made_the_owner_of_a_course() throws Exception {
        when(courseRepository.findById(7L)).thenReturn(Optional.of(course));
        when(userRepository.findById(5L)).thenReturn(Optional.of(User.builder().id(5L).build()));

        var response = mockMvc.perform(put(CHANGE_COURSE + "&ownerId=5").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        assertEquals("User with id 5 is not an instructor or an admin", responseToJson(response).get("message"));
        verify(courseRepository, never()).save(any());
        verify(gameRepository, never()).saveAll(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void changing_the_owner_of_a_course_that_does_not_exist_is_an_error() throws Exception {
        when(courseRepository.findById(7L)).thenReturn(Optional.empty());

        var response = mockMvc.perform(put(CHANGE_COURSE + "&ownerId=5").with(csrf()))
                .andExpect(status().isNotFound()).andReturn();

        assertEquals("Course with id 7 not found", responseToJson(response).get("message"));
    }

    // changing the owner of a game

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void an_admin_can_make_an_admin_the_owner_of_a_game() throws Exception {
        when(gameRepository.findForUpdate(9L)).thenReturn(Optional.of(game));
        when(userRepository.findById(5L))
                .thenReturn(Optional.of(User.builder().id(5L).admin(true).build()));

        var response = mockMvc.perform(put(CHANGE_GAME + "&ownerId=5").with(csrf()))
                .andExpect(status().isOk()).andReturn();

        assertEquals("Owner of game with id 9 changed", responseToJson(response).get("message"));
        verify(gameRepository).save(Game.builder().id(9L).name("Chem Cows").ownerId(5L).build());
        verify(consentBriefingService).giveOwnerOfGame(Game.builder().id(9L).name("Chem Cows").ownerId(5L).build());
    }

    // changing the owner of a briefing

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void an_admin_can_make_an_instructor_the_owner_of_a_briefing() throws Exception {
        when(userRepository.findById(5L))
                .thenReturn(Optional.of(User.builder().id(5L).instructor(true).build()));

        var response = mockMvc.perform(put(CHANGE_BRIEFING + "&ownerId=5").with(csrf()))
                .andExpect(status().isOk()).andReturn();

        assertEquals("Owner of consent briefing with id 8 changed", responseToJson(response).get("message"));
        verify(consentBriefingService).changeOwner(8L, 5L);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void a_player_cannot_be_made_the_owner_of_a_briefing() throws Exception {
        when(userRepository.findById(5L)).thenReturn(Optional.of(User.builder().id(5L).build()));

        var response = mockMvc.perform(put(CHANGE_BRIEFING + "&ownerId=5").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        assertEquals("User with id 5 is not an instructor or an admin", responseToJson(response).get("message"));
        verifyNoInteractions(consentBriefingService);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void the_owner_of_a_briefing_in_a_game_is_not_changed() throws Exception {
        when(userRepository.findById(5L))
                .thenReturn(Optional.of(User.builder().id(5L).instructor(true).build()));
        doThrow(new ConsentBriefingRefusedException("It is in game \"Chem Cows\"."))
                .when(consentBriefingService).changeOwner(8L, 5L);

        var response = mockMvc.perform(put(CHANGE_BRIEFING + "&ownerId=5").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        assertEquals("It is in game \"Chem Cows\".", responseToJson(response).get("message"));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void the_owner_of_a_game_is_not_changed_when_its_course_does_not_allow_it() throws Exception {
        when(gameRepository.findForUpdate(9L)).thenReturn(Optional.of(game));
        when(userRepository.findById(5L))
                .thenReturn(Optional.of(User.builder().id(5L).instructor(true).build()));
        var refusal = new GameOwnerChangeDeniedException("\"Chem Cows\"", "CHEM 123 - Cows (F26)", "Ada");
        doThrow(refusal).when(courseAccessService).checkCanChangeGameOwner(game, 5L);

        var response = mockMvc.perform(put(CHANGE_GAME + "&ownerId=5").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        assertEquals("GameOwnerChangeDeniedException", responseToJson(response).get("type"));
        assertEquals(refusal.getMessage(), responseToJson(response).get("message"));
        verify(gameRepository, never()).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void somebody_who_does_not_exist_cannot_be_made_the_owner_of_a_game() throws Exception {
        when(gameRepository.findForUpdate(9L)).thenReturn(Optional.of(game));
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        var response = mockMvc.perform(put(CHANGE_GAME + "&ownerId=5").with(csrf()))
                .andExpect(status().isNotFound()).andReturn();

        assertEquals("User with id 5 not found", responseToJson(response).get("message"));
        verify(gameRepository, never()).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void a_player_cannot_be_made_the_owner_of_a_game() throws Exception {
        when(gameRepository.findForUpdate(9L)).thenReturn(Optional.of(game));
        when(userRepository.findById(5L)).thenReturn(Optional.of(User.builder().id(5L).build()));

        var response = mockMvc.perform(put(CHANGE_GAME + "&ownerId=5").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        assertEquals("User with id 5 is not an instructor or an admin", responseToJson(response).get("message"));
        verify(gameRepository, never()).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void changing_the_owner_of_a_game_that_does_not_exist_is_an_error() throws Exception {
        when(gameRepository.findForUpdate(9L)).thenReturn(Optional.empty());

        var response = mockMvc.perform(put(CHANGE_GAME + "&ownerId=5").with(csrf()))
                .andExpect(status().isNotFound()).andReturn();

        assertEquals("Game with id 9 not found", responseToJson(response).get("message"));
    }
}
