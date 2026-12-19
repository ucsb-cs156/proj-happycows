package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.services.FarmerLookupService;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import edu.ucsb.cs156.happiercows.services.CourseAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@WebMvcTest(controllers = ProfitsController.class)
@Import(FarmerLookupService.class)
public class ProfitsControllerTests extends ControllerTestCase {
    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    ProfitRepository profitRepository;

    @MockBean
    FarmerRepository farmerRepository;

    @MockBean
    UserRepository userRepository;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    CourseAccessService courseAccessService;

    @MockBean
    GameAccessService gameAccessService;

    User user = User.builder().id(1).build();
    Game game = Game.builder().id(1).build();
    Farmer uc1 = Farmer.builder().user(user)
            .game(game).build();

    LocalDateTime t1 = LocalDateTime.parse("2022-03-05T15:50:10");

    Profit p1 = Profit.builder().id(41).amount(123.45).timestamp(t1).farmer(uc1).numCows(1).avgCowHealth(80).build();
    Profit p2 = Profit.builder().id(42).amount(23.45).timestamp(t1).farmer(uc1).numCows(1).avgCowHealth(80).build();
    Profit p3 = Profit.builder().id(43).amount(3.45).timestamp(t1).farmer(uc1).numCows(1).avgCowHealth(80).build();

    List<Profit> profits = List.of(p1);
    List<Profit> profits2 = List.of(p1, p2, p3);

    @BeforeEach
    public void gameExists() {
        when(gameRepository.findById(2L)).thenReturn(Optional.of(Game.builder().id(2L).build()));
    }

    // A player who is no longer on the roster of the game's course gets the
    // same answer here as from the farmer and herd endpoints.
    @WithMockUser(roles = {"USER"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/all/gameid", "/api/profits/paged/gameid"})
    public void user_not_enrolled_in_linked_course_cannot_get_profits(String url) throws Exception {
        Game courseGame = Game.builder().id(2L).courseId(5L).build();
        when(gameRepository.findById(2L)).thenReturn(Optional.of(courseGame));
        when(courseAccessService.isEligibleForGame(any(), eq(courseGame))).thenReturn(false);

        MvcResult response = mockMvc.perform(get(url + "?gameId=2"))
                .andExpect(status().isForbidden()).andReturn();

        assertEquals("NotEnrolledInCourseAssociatedWithGameException", responseToJson(response).get("type"));
        verifyNoInteractions(farmerRepository, profitRepository);
    }

    // An admin can still see the profits of a farmer who is not on the roster.
    @WithMockUser(roles = {"ADMIN"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/all", "/api/profits/paged"})
    public void admin_endpoints_do_not_check_enrollment(String url) throws Exception {
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(uc1));
        when(profitRepository.findAllByFarmer(uc1)).thenReturn(List.of());

        mockMvc.perform(get(url + "?userId=1&gameId=2")).andExpect(status().isOk());

        verify(gameAccessService).checkCanManageGame(any(), eq(2L));
        verifyNoInteractions(courseAccessService, gameRepository);
    }

    @WithMockUser(roles = {"USER"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/all", "/api/profits/paged"})
    public void player_cannot_read_another_farmers_profits(String url) throws Exception {
        mockMvc.perform(get(url + "?userId=1&gameId=2")).andExpect(status().isForbidden());
        verifyNoInteractions(gameAccessService, farmerRepository, profitRepository);
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/all", "/api/profits/paged"})
    public void instructor_can_read_owned_game_profits(String url) throws Exception {
        when(farmerRepository.findByGameIdAndUserId(1L, 1L)).thenReturn(Optional.of(uc1));
        when(profitRepository.findAllByFarmer(uc1)).thenReturn(profits);

        mockMvc.perform(get(url + "?userId=1&gameId=1")).andExpect(status().isOk());

        verify(gameAccessService).checkCanManageGame(any(), eq(1L));
        verify(profitRepository).findAllByFarmer(uc1);
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/all", "/api/profits/paged"})
    public void instructor_cannot_read_other_game_profits(String url) throws Exception {
        doThrow(new AccessDeniedException("denied")).when(gameAccessService)
                .checkCanManageGame(any(), eq(2L));

        mockMvc.perform(get(url + "?userId=1&gameId=2")).andExpect(status().isForbidden());

        verify(gameAccessService).checkCanManageGame(any(), eq(2L));
        verifyNoInteractions(farmerRepository, profitRepository);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void get_profits_all_game_nonexistent_using_game_id() throws Exception {
        MvcResult response = mockMvc.perform(get("/api/profits/all/gameid?gameId=2").contentType("application/json"))
                .andExpect(status().isNotFound()).andReturn();

        verify(farmerRepository, times(1)).findByGameIdAndUserId(2L, 1L);

        Map<String, Object> json = responseToJson(response);
        assertEquals("EntityNotFoundException", json.get("type"));
        assertEquals("Farmer with gameId 2 and userId 1 not found",
                json.get("message"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void get_profits_all_game_using_game_id() throws Exception {
        Farmer expectedFarmer = p1.getFarmer();
        when(profitRepository.findAllByFarmer(uc1)).thenReturn(profits);
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(expectedFarmer));

        MvcResult response = mockMvc.perform(get("/api/profits/all/gameid?gameId=2")).andDo(print())
                .andExpect(status().isOk()).andReturn();

        verify(profitRepository, times(1)).findAllByFarmer(uc1);

        String responseString = response.getResponse().getContentAsString();
        List<Profit> actualProfits = objectMapper.readValue(responseString, new TypeReference<List<Profit>>() {
        });

        // json serialized result doesn't include farmer.user or farmer.game,
        // so we exclude them from expected
        System.out.println("Hello world");
        p1.getFarmer().setUser(null);
        p1.getFarmer().setGame(null);

        assertEquals(profits, actualProfits);
    }
        @WithMockUser(roles = {"ADMIN"})
    @Test
    public void admin_get_profits_all_game_nonexistent_using_game_id() throws Exception {
        MvcResult response = mockMvc.perform(get("/api/profits/all?userId=1&gameId=2").contentType("application/json"))
                .andExpect(status().isNotFound()).andReturn();

        verify(farmerRepository, times(1)).findByGameIdAndUserId(2L, 1L);

        Map<String, Object> json = responseToJson(response);
        assertEquals("EntityNotFoundException", json.get("type"));
        assertEquals("Farmer with gameId 2 and userId 1 not found",
                json.get("message"));
    }
        @WithMockUser(roles = {"ADMIN"})
    @Test
    public void admin_get_profits_all_game_using_game_id() throws Exception {
        Farmer expectedFarmer = p1.getFarmer();
        when(profitRepository.findAllByFarmer(uc1)).thenReturn(profits);
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(expectedFarmer));

        MvcResult response = mockMvc.perform(get("/api/profits/all?userId=1&gameId=2")).andDo(print())
                .andExpect(status().isOk()).andReturn();

        verify(profitRepository, times(1)).findAllByFarmer(uc1);

        String responseString = response.getResponse().getContentAsString();
        List<Profit> actualProfits = objectMapper.readValue(responseString, new TypeReference<List<Profit>>() {
        });

        // json serialized result doesn't include farmer.user or farmer.game,
        // so we exclude them from expected
        System.out.println("Hello world");
        p1.getFarmer().setUser(null);
        p1.getFarmer().setGame(null);

        assertEquals(profits, actualProfits);
    }


    @WithMockUser(roles = {"USER"})
    @Test
    public void get_profits_all_game_nonexistent_using_game_id_with_pagination() throws Exception {
        MvcResult response = mockMvc.perform(get("/api/profits/paged/gameid?gameId=2").contentType("application/json"))
                .andExpect(status().isNotFound()).andReturn();

        verify(farmerRepository, times(1)).findByGameIdAndUserId(2L, 1L);

        Map<String, Object> json = responseToJson(response);
        assertEquals("EntityNotFoundException", json.get("type"));
        assertEquals("Farmer with gameId 2 and userId 1 not found",
                json.get("message"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void get_profits_all_game_using_game_id_with_pagination() throws Exception {
        Farmer expectedFarmer = p1.getFarmer();

        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(expectedFarmer));

        // Mocking the behavior for pagination
        Page<Profit> profitPage = new PageImpl<>(profits);
        when(profitRepository.findAllByFarmer(eq(uc1))).thenReturn(profitPage);

        MvcResult response = mockMvc.perform(get("/api/profits/paged/gameid?gameId=2&pageNumber=0&pageSize=7"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(profitPage.getTotalElements()))
                .andExpect(jsonPath("$.content[0].amount").value(p1.getAmount())) // Example check for an attribute
                .andReturn();

        String responseString = response.getResponse().getContentAsString();
        JsonNode jsonResponse = objectMapper.readTree(responseString);

        assertEquals(0, jsonResponse.get("number").asInt());
        assertEquals(7, jsonResponse.get("size").asInt());
        assertEquals(1, jsonResponse.get("totalPages").asInt());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void get_profits_all_game_using_game_id_with_pagination_2() throws Exception {
        Farmer expectedFarmer = p1.getFarmer();

        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(expectedFarmer));

        // Mocking the behavior for pagination
        Page<Profit> profitPage = new PageImpl<>(profits2);
        when(profitRepository.findAllByFarmer(eq(uc1))).thenReturn(profitPage);

        MvcResult response = mockMvc.perform(get("/api/profits/paged/gameid?gameId=2&pageNumber=1&pageSize=2"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andReturn();

        String responseString = response.getResponse().getContentAsString();
        JsonNode jsonResponse = objectMapper.readTree(responseString);

        assertEquals(3, jsonResponse.get("totalElements").asInt());
        assertEquals(2, jsonResponse.get("totalPages").asInt());
        assertEquals(p3.getAmount(), jsonResponse.get("content").get(0).get("amount").asDouble(), 0.01);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void admin_get_profits_all_game_nonexistent_using_game_id_with_pagination() throws Exception {
        MvcResult response = mockMvc.perform(get("/api/profits/paged?userId=1&gameId=2").contentType("application/json"))
                .andExpect(status().isNotFound()).andReturn();

        verify(farmerRepository, times(1)).findByGameIdAndUserId(2L, 1L);

        Map<String, Object> json = responseToJson(response);
        assertEquals("EntityNotFoundException", json.get("type"));
        assertEquals("Farmer with gameId 2 and userId 1 not found",
                json.get("message"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void non_admin_cannot_get_profits_paged_with_explicit_userId() throws Exception {
        mockMvc.perform(get("/api/profits/paged?userId=1&gameId=2").contentType("application/json"))
                .andExpect(status().isForbidden());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void admin_get_profits_all_game_using_game_id_with_pagination() throws Exception {
        Farmer expectedFarmer = p1.getFarmer();

        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(expectedFarmer));

        // Mocking the behavior for pagination
        Page<Profit> profitPage = new PageImpl<>(profits);
        when(profitRepository.findAllByFarmer(eq(uc1))).thenReturn(profitPage);

        MvcResult response = mockMvc.perform(get("/api/profits/paged?userId=1&gameId=2&pageNumber=0&pageSize=7"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(profitPage.getTotalElements()))
                .andExpect(jsonPath("$.content[0].amount").value(p1.getAmount()))
                .andReturn();

        String responseString = response.getResponse().getContentAsString();
        JsonNode jsonResponse = objectMapper.readTree(responseString);

        assertEquals(0, jsonResponse.get("number").asInt());
        assertEquals(7, jsonResponse.get("size").asInt());
        assertEquals(1, jsonResponse.get("totalPages").asInt());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void admin_get_profits_all_game_using_game_id_with_pagination_2() throws Exception {
        Farmer expectedFarmer = p1.getFarmer();

        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(expectedFarmer));

        // Mocking the behavior for pagination
        Page<Profit> profitPage = new PageImpl<>(profits2);
        when(profitRepository.findAllByFarmer(eq(uc1))).thenReturn(profitPage);

        MvcResult response = mockMvc.perform(get("/api/profits/paged?userId=1&gameId=2&pageNumber=1&pageSize=2"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andReturn();

        String responseString = response.getResponse().getContentAsString();
        JsonNode jsonResponse = objectMapper.readTree(responseString);

        assertEquals(3, jsonResponse.get("totalElements").asInt());
        assertEquals(2, jsonResponse.get("totalPages").asInt());
        assertEquals(p3.getAmount(), jsonResponse.get("content").get(0).get("amount").asDouble(), 0.01);
    }
}
