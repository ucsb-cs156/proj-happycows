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
import org.springframework.data.domain.Sort;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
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
        when(profitRepository.findAllByFarmer(uc1)).thenReturn(profits);
        when(profitRepository.findAllByFarmer(eq(uc1), any(Pageable.class))).thenReturn(new PageImpl<>(profits));

        MvcResult response = mockMvc.perform(get(url + "?userId=1&gameId=2")).andExpect(status().isOk()).andReturn();

        assertTrue(response.getResponse().getContentAsString().contains("123.45"), url);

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
        when(profitRepository.findAllByFarmer(eq(uc1), any(Pageable.class))).thenReturn(new PageImpl<>(profits));

        MvcResult response = mockMvc.perform(get(url + "?userId=1&gameId=1")).andExpect(status().isOk()).andReturn();

        verify(gameAccessService).checkCanManageGame(any(), eq(1L));
        assertTrue(response.getResponse().getContentAsString().contains("123.45"), url);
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

    // The order is spelled out here, not taken from the controller, so that
    // this test fails if the order changes. ProfitsPagingIT checks that the
    // database really returns the profits in this order (see issue #533).
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("timestamp"), Sort.Order.desc("id"));

    private void expectSecondPageOfThree(String url) throws Exception {
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(uc1));
        when(profitRepository.findAllByFarmer(eq(uc1), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(p3, p2), PageRequest.of(1, 2, NEWEST_FIRST), 5));

        MvcResult response = mockMvc.perform(get(url + "&pageNumber=1&pageSize=2"))
                .andExpect(status().isOk())
                .andReturn();

        verify(profitRepository).findAllByFarmer(uc1, PageRequest.of(1, 2, NEWEST_FIRST));
        JsonNode json = objectMapper.readTree(response.getResponse().getContentAsString());
        assertEquals(2, json.get("content").size());
        assertEquals(p3.getAmount(), json.get("content").get(0).get("amount").asDouble(), 0.01);
        assertEquals(p2.getAmount(), json.get("content").get(1).get("amount").asDouble(), 0.01);
        assertEquals(1, json.get("number").asInt());
        assertEquals(2, json.get("size").asInt());
        assertEquals(5, json.get("totalElements").asInt());
        assertEquals(3, json.get("totalPages").asInt());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void get_one_page_of_profits_newest_first_using_game_id() throws Exception {
        expectSecondPageOfThree("/api/profits/paged/gameid?gameId=2");
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void admin_get_one_page_of_profits_newest_first() throws Exception {
        expectSecondPageOfThree("/api/profits/paged?userId=1&gameId=2");
    }

    // Page 0 and a page size of 1 are the smallest values allowed.
    @WithMockUser(roles = {"ADMIN", "USER"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/paged/gameid?gameId=2", "/api/profits/paged?userId=1&gameId=2"})
    public void the_first_page_and_a_page_size_of_one_are_allowed(String url) throws Exception {
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(uc1));
        when(profitRepository.findAllByFarmer(eq(uc1), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(p1), PageRequest.of(0, 1, NEWEST_FIRST), 3));

        mockMvc.perform(get(url + "&pageNumber=0&pageSize=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].amount").value(p1.getAmount()));

        verify(profitRepository).findAllByFarmer(uc1, PageRequest.of(0, 1, NEWEST_FIRST));
    }

    @WithMockUser(roles = {"ADMIN", "USER"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/paged/gameid?gameId=2", "/api/profits/paged?userId=1&gameId=2"})
    public void without_a_page_number_or_size_the_first_seven_profits_are_returned(String url) throws Exception {
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(uc1));
        when(profitRepository.findAllByFarmer(eq(uc1), any(Pageable.class)))
                .thenReturn(new PageImpl<>(profits, PageRequest.of(0, 7, NEWEST_FIRST), 1));

        mockMvc.perform(get(url)).andExpect(status().isOk());

        verify(profitRepository).findAllByFarmer(uc1, PageRequest.of(0, 7, NEWEST_FIRST));
    }

    private void expectRefusal(String url, String message) throws Exception {
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(uc1));

        MvcResult response = mockMvc.perform(get(url))
                .andExpect(status().isBadRequest())
                .andReturn();

        Map<String, Object> json = responseToJson(response);
        assertEquals("InvalidPageRequestException", json.get("type"));
        assertEquals(message, json.get("message"));
        verify(profitRepository, never()).findAllByFarmer(any(Farmer.class), any(Pageable.class));
    }

    @WithMockUser(roles = {"ADMIN", "USER"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/paged/gameid?gameId=2", "/api/profits/paged?userId=1&gameId=2"})
    public void a_negative_page_number_is_refused(String url) throws Exception {
        expectRefusal(url + "&pageNumber=-1&pageSize=5", "pageNumber must be 0 or more, not -1");
    }

    @WithMockUser(roles = {"ADMIN", "USER"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/paged/gameid?gameId=2", "/api/profits/paged?userId=1&gameId=2"})
    public void a_page_size_below_one_is_refused(String url) throws Exception {
        expectRefusal(url + "&pageNumber=0&pageSize=0", "pageSize must be 1 or more, not 0");
    }

    // The page number is checked first, as in the admins' list of users.
    @WithMockUser(roles = {"ADMIN", "USER"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/profits/paged/gameid?gameId=2", "/api/profits/paged?userId=1&gameId=2"})
    public void with_both_wrong_the_page_number_is_reported(String url) throws Exception {
        expectRefusal(url + "&pageNumber=-1&pageSize=0", "pageNumber must be 0 or more, not -1");
    }
}
