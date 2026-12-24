package edu.ucsb.cs156.happiercows.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.GamePlus;
import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.GameStats;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.CourseManagementDeniedException;
import edu.ucsb.cs156.happiercows.errors.GameCourseOwnerMismatchException;
import edu.ucsb.cs156.happiercows.errors.NotEnrolledInCourseAssociatedWithGameException;
import edu.ucsb.cs156.happiercows.models.CreateGameParams;
import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.happiercows.models.DashboardSettingsParams;
import edu.ucsb.cs156.happiercows.models.HealthUpdateStrategyList;
import edu.ucsb.cs156.happiercows.repositories.GameStatsRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ConsentBriefingRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.GamePlusBuilderService;
import edu.ucsb.cs156.happiercows.services.ConsentBriefingService;
import edu.ucsb.cs156.happiercows.services.ConsentDecisionService;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import edu.ucsb.cs156.happiercows.services.CourseAccessService;
import edu.ucsb.cs156.happiercows.services.FarmerLookupService;
import edu.ucsb.cs156.happiercows.strategies.CowHealthUpdateStrategies;

@WebMvcTest(controllers = GameController.class)
@Import(GameAccessService.class)
public class GameControllerTests extends ControllerTestCase {

    @MockBean
    FarmerRepository farmerRepository;

    @MockBean
    ConsentBriefingRepository consentBriefingRepository;

    @MockBean
    ConsentBriefingService consentBriefingService;

    @MockBean
    UserRepository userRepository;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    GamePlusBuilderService gamePlusBuilderService;

    @MockBean
    GameStatsRepository gameStatsRepository;

    @MockBean
    CourseAccessService courseAccessService;

    @MockBean
    FarmerLookupService farmerLookupService;

    @MockBean
    ConsentDecisionService consentDecisionService;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    public void stubGameLockLookup() {
        when(gameRepository.findForUpdate(anyLong()))
                .thenAnswer(invocation -> gameRepository.findById(invocation.getArgument(0)));
        // A game with no consent briefing, or a player who has decided about it
        when(consentDecisionService.hasDecided(any(), any())).thenReturn(true);
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @ValueSource(strings = {"create", "update", "delete", "remove", "dashboard"})
    public void instructor_can_manage_own_game(String operation) throws Exception {
        Game game = Game.builder().id(5L).ownerId(1L).name("Original").build();
        when(gameRepository.findById(5L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(farmerRepository.findByGameId(5L)).thenReturn(List.of());
        Farmer farmer = Farmer.builder().game(game).build();
        when(farmerRepository.findByGameIdAndUserId(5L, 9L)).thenReturn(Optional.of(farmer));

        performManagementOperation(operation, 200);

        if (operation.equals("delete")) {
            verify(gameRepository).deleteById(5L);
        } else if (operation.equals("remove")) {
            verify(farmerRepository).delete(farmer);
        } else {
            ArgumentCaptor<Game> captor = ArgumentCaptor.forClass(Game.class);
            verify(gameRepository).save(captor.capture());
            assertEquals(1L, captor.getValue().getOwnerId());
        }
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @CsvSource({"update,2", "delete,2", "remove,2", "dashboard,2",
            "update,", "delete,", "remove,", "dashboard,"})
    public void instructor_cannot_manage_others_or_unowned_games(String operation, Long ownerId) throws Exception {
        Game game = Game.builder().id(5L).ownerId(ownerId).name("Original").build();
        when(gameRepository.findById(5L)).thenReturn(Optional.of(game));

        performManagementOperation(operation, 403);

        assertEquals("Original", game.getName());
        verify(gameRepository, never()).save(any());
        verify(gameRepository, never()).deleteById(any());
        verifyNoInteractions(farmerRepository, courseAccessService);
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @ValueSource(strings = {"update", "delete", "remove", "dashboard"})
    public void instructor_missing_game_is_not_created_or_modified(String operation) throws Exception {
        performManagementOperation(operation, 404);
        verify(gameRepository, never()).save(any());
        verify(gameRepository, never()).deleteById(any());
        verifyNoInteractions(farmerRepository);
    }

    @WithMockUser(roles = {"USER"})
    @ParameterizedTest
    @ValueSource(strings = {"create", "update", "delete", "remove", "dashboard"})
    public void regular_owner_cannot_manage_game(String operation) throws Exception {
        performManagementOperation(operation, 403);
        verifyNoInteractions(gameRepository, farmerRepository, courseAccessService);
    }

    private void performManagementOperation(String operation, int expectedStatus) throws Exception {
        var request = switch (operation) {
            case "create" -> post("/api/game/new")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(validParamsBuilder().build()));
            case "update" -> put("/api/game/update?id=5")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(validParamsBuilder().build()));
            case "delete" -> delete("/api/game?id=5");
            case "remove" -> delete("/api/game/5/users/9");
            case "dashboard" -> put("/api/game/dashboardSettings?id=5")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"showLeaderboard\":true}");
            default -> throw new IllegalArgumentException(operation);
        };
        mockMvc.perform(request.with(csrf())).andExpect(status().is(
                operation.equals("update") && expectedStatus == 200 ? 204 : expectedStatus));
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @ValueSource(strings = {"create", "update"})
    public void instructor_cannot_assign_game_to_unmanageable_course(String operation) throws Exception {
        Game game = Game.builder().id(5L).ownerId(1L).name("Original").courseId(7L).build();
        when(gameRepository.findById(5L)).thenReturn(Optional.of(game));
        doThrow(new CourseManagementDeniedException(42L)).when(courseAccessService)
                .checkCanLinkGameToCourse(any(), any(), any(), eq(42L));
        String body = objectMapper.writeValueAsString(validParamsBuilder().courseId(42L).build());

        mockMvc.perform((operation.equals("create") ? post("/api/game/new") : put("/api/game/update?id=5"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        assertEquals("Original", game.getName());
        assertEquals(7L, game.getCourseId());
        verify(gameRepository, never()).save(any());
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @ParameterizedTest
    @ValueSource(strings = {"create", "update"})
    public void instructor_can_assign_owned_course(String operation) throws Exception {
        Game game = Game.builder().id(5L).ownerId(1L).build();
        when(gameRepository.findById(5L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));
        String body = objectMapper.writeValueAsString(validParamsBuilder().courseId(42L).build());

        mockMvc.perform((operation.equals("create") ? post("/api/game/new") : put("/api/game/update?id=5"))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(operation.equals("create") ? 200 : 204));

        verify(courseAccessService).checkCanLinkGameToCourse(any(), any(), any(), eq(42L));
        ArgumentCaptor<Game> captor = ArgumentCaptor.forClass(Game.class);
        verify(gameRepository).save(captor.capture());
        assertEquals(42L, captor.getValue().getCourseId());
        assertEquals(1L, captor.getValue().getOwnerId());
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void managed_games_are_owned_and_newest_first() throws Exception {
        Game older = Game.builder().id(2L).ownerId(1L).build();
        Game newer = Game.builder().id(5L).ownerId(1L).build();
        when(gameRepository.findAll()).thenReturn(List.of(older,
                Game.builder().id(9L).ownerId(2L).build(), Game.builder().id(8L).build(), newer));
        List<Game> expected = List.of(newer, older);
        List<GamePlus> plus = expected.stream().map(game -> GamePlus.builder().game(game).totalUsers(0).build()).toList();
        when(gamePlusBuilderService.convertToGamePlus(expected)).thenReturn(plus);

        MvcResult response = mockMvc.perform(get("/api/game/managedplus"))
                .andExpect(status().isOk()).andReturn();

        assertEquals(objectMapper.writeValueAsString(plus), response.getResponse().getContentAsString());
        verify(gamePlusBuilderService).convertToGamePlus(expected);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void managed_games_include_every_game_for_admin() throws Exception {
        Game first = Game.builder().id(1L).ownerId(2L).build();
        Game last = Game.builder().id(3L).build();
        when(gameRepository.findAll()).thenReturn(List.of(first, last));

        mockMvc.perform(get("/api/game/managedplus")).andExpect(status().isOk());

        verify(gamePlusBuilderService).convertToGamePlus(List.of(last, first));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void admin_can_ask_for_only_the_games_that_they_own() throws Exception {
        Game older = Game.builder().id(2L).ownerId(1L).build();
        Game newer = Game.builder().id(5L).ownerId(1L).build();
        when(gameRepository.findAll()).thenReturn(List.of(older,
                Game.builder().id(9L).ownerId(2L).build(), Game.builder().id(8L).build(), newer));

        mockMvc.perform(get("/api/game/managedplus?ownOnly=true")).andExpect(status().isOk());

        verify(gamePlusBuilderService).convertToGamePlus(List.of(newer, older));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void managed_games_are_not_available_to_players() throws Exception {
        mockMvc.perform(get("/api/game/managedplus")).andExpect(status().isForbidden());
        verifyNoInteractions(gameRepository, gamePlusBuilderService);
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void owner_can_see_histogram_without_joining_or_player_visibility() throws Exception {
        when(gameRepository.findById(1L)).thenReturn(Optional.of(Game.builder().id(1L).ownerId(1L).build()));
        when(farmerRepository.findByGameId(1L)).thenReturn(List.of(Farmer.builder().numOfCows(3).build()));

        MvcResult response = mockMvc.perform(get("/api/game/numcows?gameId=1"))
                .andExpect(status().isOk()).andReturn();

        assertEquals("[3]", response.getResponse().getContentAsString());
        verifyNoInteractions(farmerLookupService);
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void instructor_cannot_bypass_histogram_access_for_another_game() throws Exception {
        Game game = Game.builder().id(1L).ownerId(2L).showLeaderboard(false).build();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
        when(farmerLookupService.getOwnFarmer(any(User.class), eq(1L)))
                .thenReturn(Farmer.builder().game(game).build());

        mockMvc.perform(get("/api/game/numcows?gameId=1")).andExpect(status().isForbidden());

        verifyNoInteractions(farmerRepository);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void getDefaultGameValuesTest() throws Exception {
        Map<String, Object> expectedDefaults = Map.of(
                "id", 0,
                "name", "null",
                "cowPrice", 100.0,
                "milkPrice", 1.0,
                "startingBalance", 10000.0,
                "degradationRate", 0.001,
                "carryingCapacity", 100,
                "capacityPerUser", 50,
                "aboveCapacityHealthUpdateStrategy", "Linear",
                "belowCapacityHealthUpdateStrategy", "Constant"
        );

        MvcResult response = mockMvc
                .perform(get("/api/game/defaults").with(csrf()))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Object> actualDefaults = objectMapper.readValue(
                response.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});

        assertEquals(expectedDefaults.get("id"), actualDefaults.get("id"));
        assertEquals(expectedDefaults.get("cowPrice"), actualDefaults.get("cowPrice"));
        assertEquals(0.0, actualDefaults.get("purchaseFee"));
        assertEquals(0.0, actualDefaults.get("sellingFee"));
        assertEquals(expectedDefaults.get("milkPrice"), actualDefaults.get("milkPrice"));
        assertEquals(expectedDefaults.get("startingBalance"), actualDefaults.get("startingBalance"));
        assertEquals(expectedDefaults.get("degradationRate"), actualDefaults.get("degradationRate"));
        assertEquals(expectedDefaults.get("carryingCapacity"), actualDefaults.get("carryingCapacity"));
        assertEquals(expectedDefaults.get("capacityPerUser"), actualDefaults.get("capacityPerUser"));
        assertEquals(expectedDefaults.get("aboveCapacityHealthUpdateStrategy"), actualDefaults.get("aboveCapacityHealthUpdateStrategy"));
        assertEquals(expectedDefaults.get("belowCapacityHealthUpdateStrategy"), actualDefaults.get("belowCapacityHealthUpdateStrategy"));
        assertEquals(false, actualDefaults.get("hidden"));
    }


    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(1.25)
                .sellingFee(2.50)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
                .hidden(false)
                .ownerId(1L) // whoever is logged in
                .build();

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(1.25)
                .sellingFee(2.50)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant.name())
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear.name())
                .hidden(false)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);
        String expectedResponse = objectMapper.writeValueAsString(game);

        when(gameRepository.save(game))
                .thenReturn(game);

        MvcResult response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andReturn();

        verify(gameRepository, times(1)).save(game);

        String actualResponse = response.getResponse().getContentAsString();
        assertEquals(expectedResponse, actualResponse);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_withCourseId() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(1.50)
                .sellingFee(2.50)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
                .hidden(false)
                .courseId(5L)
                .ownerId(1L) // whoever is logged in
                .build();

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(1.50)
                .sellingFee(2.50)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant.name())
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear.name())
                .hidden(false)
                .courseId(5L)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);
        String expectedResponse = objectMapper.writeValueAsString(game);

        when(gameRepository.save(game))
                .thenReturn(game);

        MvcResult response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andReturn();

        verify(gameRepository, times(1)).save(game);

        String actualResponse = response.getResponse().getContentAsString();
        assertEquals(expectedResponse, actualResponse);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameWithConsentBriefingChoosesItAfterTheGameIsSaved() throws Exception {
        Game savedGame = new Game();
        savedGame.setId(71L);
        when(gameRepository.save(any(Game.class))).thenReturn(savedGame);
        CreateGameParams params = CreateGameParams.builder()
                .name("Briefing game")
                .cowPrice(1)
                .milkPrice(1)
                .startingBalance(10)
                .startingDate(LocalDateTime.parse("2026-01-01T00:00:00"))
                .lastDate(LocalDateTime.parse("2026-02-01T00:00:00"))
                .degradationRate(0.1)
                .capacityPerUser(10)
                .carryingCapacity(10)
                .consentBriefingId(8L)
                .build();

        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(params)))
                .andExpect(status().isOk());

        verify(consentBriefingService).chooseBriefing(savedGame, 8L, 1L, true);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGamePassesOnTheChosenConsentBriefingOrNone() throws Exception {
        Game game = Game.builder().id(72L).consentBriefingId(8L).build();
        when(gameRepository.findById(72L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));
        CreateGameParams params = validGameParams();

        for (Long chosen : new Long[] {9L, null}) {
            params.setConsentBriefingId(chosen);
            mockMvc.perform(put("/api/game/update?id=72").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(params)))
                    .andExpect(status().isNoContent());

            verify(consentBriefingService).chooseBriefing(game, chosen, 1L, true);
        }
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void eligiblePlayerCanReadGameConsentBriefing() throws Exception {
        Game game = Game.builder().id(12L).consentBriefingId(8L).build();
        ConsentBriefing briefing = new ConsentBriefing();
        briefing.setId(8L);
        when(gameRepository.findById(12L)).thenReturn(Optional.of(game));
        when(courseAccessService.isEligibleForGame(any(User.class), eq(game))).thenReturn(true);
        when(consentBriefingRepository.findById(8L)).thenReturn(Optional.of(briefing));

        MvcResult response = mockMvc.perform(get("/api/game/consent-briefing?gameId=12"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(objectMapper.writeValueAsString(briefing),
                response.getResponse().getContentAsString());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void missingGameReturnsNotFoundWhenReadingConsentBriefing() throws Exception {
        when(gameRepository.findById(12L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/game/consent-briefing?gameId=12"))
                .andExpect(status().isNotFound());
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorCanUpdateOwnedGame() throws Exception {
        Game game = Game.builder().id(91L).ownerId(1L).build();
        when(gameRepository.findById(91L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(put("/api/game/update?id=91").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParams())))
                .andExpect(status().isNoContent());
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorCannotUpdateAnotherOwnersGame() throws Exception {
        Game game = Game.builder().id(92L).ownerId(2L).build();
        when(gameRepository.findById(92L)).thenReturn(Optional.of(game));

        mockMvc.perform(put("/api/game/update?id=92").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParams())))
                .andExpect(status().isForbidden());
    }

    // An instructor may link a game only to a course they own (#438). The rule
    // itself is tested in CourseAccessServiceTests; these tests check that
    // creating and editing a game apply it.

    private CreateGameParams validGameParamsInCourse(Long courseId) {
        CreateGameParams params = validGameParams();
        params.setCourseId(courseId);
        return params;
    }

    private void refuseCourse(long courseId) {
        doThrow(new CourseManagementDeniedException(courseId))
                .when(courseAccessService).checkCanLinkGameToCourse(any(), any(), any(), eq(courseId));
    }

    private void assertRefused(MvcResult response, String message) throws Exception {
        Map<String, Object> json = responseToJson(response);
        assertEquals("CourseManagementDeniedException", json.get("type"));
        assertEquals(message, json.get("message"));
    }

    // See issue #499: an admin can choose the owner of a new game.

    private CreateGameParams paramsWithOwner(Long ownerId, Long courseId) {
        CreateGameParams params = validGameParamsInCourse(courseId);
        params.setOwnerId(ownerId);
        params.setConsentBriefingId(8L);
        return params;
    }

    /** Creates the game, and returns the owner that it was saved with. */
    private Long createAndGetOwner(CreateGameParams params) throws Exception {
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));
        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(params)))
                .andExpect(status().isOk());
        ArgumentCaptor<Game> saved = ArgumentCaptor.forClass(Game.class);
        verify(gameRepository).save(saved.capture());
        return saved.getValue().getOwnerId();
    }

    @WithMockUser(roles = {"ADMIN"})
    @ParameterizedTest
    @CsvSource({ "true,false", "false,true", "true,true" })
    public void an_admin_can_create_a_game_for_an_instructor_or_an_admin(boolean instructor, boolean admin) throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(
                User.builder().id(7L).fullName("Ines Instructor").instructor(instructor).admin(admin).build()));

        assertEquals(7L, createAndGetOwner(paramsWithOwner(7L, 5L)));

        // the course and the briefing must be the new owner's, and those
        // checks know who is asking
        ArgumentCaptor<CurrentUser> asking = ArgumentCaptor.forClass(CurrentUser.class);
        verify(courseAccessService).checkCanLinkGameToCourse(asking.capture(), eq(7L), eq("Game"), eq(5L));
        assertEquals(1L, asking.getValue().getUser().getId());
        ArgumentCaptor<Game> game = ArgumentCaptor.forClass(Game.class);
        verify(consentBriefingService).chooseBriefing(game.capture(), eq(8L), eq(1L), eq(true));
        assertEquals(7L, game.getValue().getOwnerId());
    }

    @WithMockUser(roles = {"ADMIN"})
    @ParameterizedTest
    @CsvSource(value = { "NULL", "1" }, nullValues = "NULL")
    public void a_game_belongs_to_the_admin_who_creates_it_unless_they_choose_somebody_else(Long ownerId) throws Exception {
        assertEquals(1L, createAndGetOwner(paramsWithOwner(ownerId, null)));

        verify(userRepository, never()).findById(any());
        verify(courseAccessService).checkCanLinkGameToCourse(any(), eq(1L), eq("Game"), isNull());
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @ParameterizedTest
    @CsvSource(value = { "NULL", "1" }, nullValues = "NULL")
    public void an_instructor_s_game_is_their_own(Long ownerId) throws Exception {
        assertEquals(1L, createAndGetOwner(paramsWithOwner(ownerId, 5L)));
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void an_instructor_can_t_create_a_game_for_somebody_else() throws Exception {
        MvcResult response = mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paramsWithOwner(7L, null))))
                .andExpect(status().isForbidden())
                .andReturn();

        assertEquals(Map.of(
                "type", "GameOwnerChoiceDeniedException",
                "message", "Only an admin can create a game for somebody else. Leave out the owner, and the game will be yours."),
                responseToJson(response));
        verify(userRepository, never()).findById(any());
        verify(gameRepository, never()).save(any(Game.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @ParameterizedTest
    @CsvSource(value = { "Pat Player,pat@ucsb.edu,Pat Player", "NULL,pat@ucsb.edu,pat@ucsb.edu" }, nullValues = "NULL")
    public void an_admin_can_t_create_a_game_for_somebody_who_can_t_own_one(String fullName, String email, String named) throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(
                User.builder().id(7L).fullName(fullName).email(email).build()));

        MvcResult response = mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paramsWithOwner(7L, null))))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertEquals(Map.of(
                "type", "GameOwnerRefusedException",
                "message", named + " can't own a game, because they are not an instructor or an admin."
                        + " Choose another owner, or first make them an instructor on the Users page."),
                responseToJson(response));
        verify(gameRepository, never()).save(any(Game.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void an_admin_can_t_create_a_game_for_a_user_who_doesn_t_exist() throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        MvcResult response = mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paramsWithOwner(7L, null))))
                .andExpect(status().isNotFound())
                .andReturn();

        assertEquals("User with id 7 not found", responseToJson(response).get("message"));
        verify(gameRepository, never()).save(any(Game.class));
    }

    /** Checks that the course was checked for this user, and their game. */
    private void verifyCourseChecked(long courseId, String gameName) {
        ArgumentCaptor<CurrentUser> currentUserCaptor = ArgumentCaptor.forClass(CurrentUser.class);
        verify(courseAccessService).checkCanLinkGameToCourse(
                currentUserCaptor.capture(), eq(1L), eq(gameName), eq(courseId));
        assertEquals(1L, currentUserCaptor.getValue().getUser().getId());
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorCreatingGameChecksItsCourse() throws Exception {
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParamsInCourse(5L))))
                .andExpect(status().isOk());

        verifyCourseChecked(5L, "Game");
        verify(gameRepository).save(any(Game.class));
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorCannotCreateGameInCourseTheyCannotManage() throws Exception {
        refuseCourse(5L);

        MvcResult response = mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParamsInCourse(5L))))
                .andExpect(status().isForbidden())
                .andReturn();

        assertRefused(response, "You cannot manage the course with id 5");
        verify(gameRepository, never()).save(any(Game.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void creatingGameThroughUpdateEndpointChecksItsCourse() throws Exception {
        when(gameRepository.findById(94L)).thenReturn(Optional.empty());
        doThrow(new GameCourseOwnerMismatchException("\"Game\"", "Admin", "CS 156 - App (F26)", "Instructor"))
                .when(courseAccessService).checkCanLinkGameToCourse(any(), any(), any(), eq(5L));

        MvcResult response = mockMvc.perform(put("/api/game/update?id=94").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParamsInCourse(5L))))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertEquals("GameCourseOwnerMismatchException", responseToJson(response).get("type"));
        verify(gameRepository, never()).save(any(Game.class));
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorMovingTheirGameToAnotherCourseChecksTheNewCourse() throws Exception {
        Game game = Game.builder().id(91L).ownerId(1L).courseId(4L).build();
        when(gameRepository.findById(91L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(put("/api/game/update?id=91").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParamsInCourse(5L))))
                .andExpect(status().isNoContent());

        verifyCourseChecked(5L, "Game");
        assertEquals(5L, game.getCourseId());
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorCannotMoveTheirGameIntoCourseTheyCannotManage() throws Exception {
        Game game = Game.builder().id(91L).ownerId(1L).courseId(4L).build();
        when(gameRepository.findById(91L)).thenReturn(Optional.of(game));
        refuseCourse(5L);

        MvcResult response = mockMvc.perform(put("/api/game/update?id=91").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParamsInCourse(5L))))
                .andExpect(status().isForbidden())
                .andReturn();

        assertRefused(response, "You cannot manage the course with id 5");
        verify(gameRepository, never()).save(any(Game.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCannotLinkGameToCourseWithAnotherOwner() throws Exception {
        String message = "Game \"Game\" is owned by Admin, but course CS 156 - Advanced App Programming (F26)"
                + " is owned by Instructor. A game and its course must have the same owner."
                + " To link them, first change the owner of the game on the List Games page,"
                + " or of the course and all of its games on the Courses page.";
        doThrow(new GameCourseOwnerMismatchException(
                "\"Game\"", "Admin", "CS 156 - Advanced App Programming (F26)", "Instructor"))
                .when(courseAccessService).checkCanLinkGameToCourse(any(), any(), any(), eq(5L));

        MvcResult response = mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParamsInCourse(5L))))
                .andExpect(status().isBadRequest())
                .andReturn();

        Map<String, Object> json = responseToJson(response);
        assertEquals("GameCourseOwnerMismatchException", json.get("type"));
        assertEquals(message, json.get("message"));
        verify(gameRepository, never()).save(any(Game.class));
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorCanEditTheirGameThatIsInSomeoneElsesCourse() throws Exception {
        Game game = Game.builder().id(91L).ownerId(1L).courseId(5L).build();
        when(gameRepository.findById(91L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));
        refuseCourse(5L);

        mockMvc.perform(put("/api/game/update?id=91").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validGameParamsInCourse(5L))))
                .andExpect(status().isNoContent());

        verify(courseAccessService, never()).checkCanLinkGameToCourse(any(), any(), any(), any());
        assertEquals(5L, game.getCourseId());
        assertEquals("Game", game.getName());
    }

    /** An instructor is not an admin, so may attach only their own briefings. */
    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void instructorAttachesConsentBriefingToTheirGameAsANonAdmin() throws Exception {
        Game game = Game.builder().id(92L).ownerId(1L).build();
        when(gameRepository.findById(92L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateGameParams params = validGameParams();
        params.setConsentBriefingId(9L);

        mockMvc.perform(put("/api/game/update?id=92").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(params)))
                .andExpect(status().isNoContent());

        verify(consentBriefingService).chooseBriefing(game, 9L, 1L, false);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanCreateGameWithConsentBriefingThroughUpdateEndpoint() throws Exception {
        Game savedGame = new Game();
        savedGame.setId(93L);
        when(gameRepository.findById(94L)).thenReturn(Optional.empty());
        when(gameRepository.save(any(Game.class))).thenReturn(savedGame);

        CreateGameParams params = validGameParams();
        params.setConsentBriefingId(9L);

        mockMvc.perform(put("/api/game/update?id=94").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(params)))
                .andExpect(status().isCreated());

        verify(consentBriefingService).chooseBriefing(savedGame, 9L, 1L, true);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void playerCannotReadBriefingForHiddenGame() throws Exception {
        Game game = Game.builder().id(12L).hidden(true).consentBriefingId(8L).build();
        when(gameRepository.findById(12L)).thenReturn(Optional.of(game));

        mockMvc.perform(get("/api/game/consent-briefing?gameId=12"))
                .andExpect(status().isBadRequest());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void playerCannotReadBriefingForIneligibleCourseGame() throws Exception {
        Game game = Game.builder().id(12L).courseId(5L).consentBriefingId(8L).build();
        when(gameRepository.findById(12L)).thenReturn(Optional.of(game));
        when(courseAccessService.isEligibleForGame(any(User.class), eq(game))).thenReturn(false);

        mockMvc.perform(get("/api/game/consent-briefing?gameId=12"))
                .andExpect(status().isForbidden());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void gameWithoutConsentBriefingReturnsNotFound() throws Exception {
        Game game = Game.builder().id(12L).build();
        when(gameRepository.findById(12L)).thenReturn(Optional.of(game));
        when(courseAccessService.isEligibleForGame(any(User.class), eq(game))).thenReturn(true);

        mockMvc.perform(get("/api/game/consent-briefing?gameId=12"))
                .andExpect(status().isNotFound());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void missingConsentBriefingReturnsNotFound() throws Exception {
        Game game = Game.builder().id(12L).consentBriefingId(8L).build();
        when(gameRepository.findById(12L)).thenReturn(Optional.of(game));
        when(courseAccessService.isEligibleForGame(any(User.class), eq(game))).thenReturn(true);
        when(consentBriefingRepository.findById(8L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/game/consent-briefing?gameId=12"))
                .andExpect(status().isNotFound());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void deletingGameReleasesTheConsentBriefingsThatNobodyDecidedAbout() throws Exception {
        when(gameRepository.findById(96L)).thenReturn(Optional.of(Game.builder().id(96L).build()));
        when(farmerRepository.findByGameId(96L)).thenReturn(List.of());

        mockMvc.perform(delete("/api/game?id=96").with(csrf()))
                .andExpect(status().isOk());

        verify(consentBriefingService).releaseUndecided(96L);
    }

    private CreateGameParams validGameParams() {
        return CreateGameParams.builder()
                .name("Game")
                .cowPrice(1)
                .milkPrice(1)
                .startingBalance(10)
                .startingDate(LocalDateTime.parse("2026-01-01T00:00:00"))
                .lastDate(LocalDateTime.parse("2026-02-01T00:00:00"))
                .degradationRate(0.1)
                .capacityPerUser(10)
                .carryingCapacity(10)
                .build();
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_withNoCowHealthUpdateStrategies() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(1.25)
                .sellingFee(2.50)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .ownerId(1L) // whoever is logged in
                .build();

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(1.25)
                .sellingFee(2.50)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .build();

        // don't include null values to simulate old frontend
        var mapperWithoutNulls = objectMapper.copy().setSerializationInclusion(JsonInclude.Include.NON_NULL);
        String requestBody = mapperWithoutNulls.writeValueAsString(parameters);

        String expectedResponse = objectMapper.writeValueAsString(game);

        when(gameRepository.save(game))
                .thenReturn(game);

        MvcResult response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andReturn();

        verify(gameRepository, times(1)).save(game);

        String actualResponse = response.getResponse().getContentAsString();
        assertEquals(expectedResponse, actualResponse);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_zeroDegradation() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(0)
                .showLeaderboard(false)
                .showChat(true)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .ownerId(1L) // whoever is logged in
                .build();

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(0)
                .showLeaderboard(false)
                .showChat(true)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);
        String expectedResponse = objectMapper.writeValueAsString(game);

        when(gameRepository.save(game))
                .thenReturn(game);

        MvcResult response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andReturn();

        verify(gameRepository, times(1)).save(game);

        String actualResponse = response.getResponse().getContentAsString();
        assertEquals(expectedResponse, actualResponse);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_withIllegalDegradationRate() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(-8.49)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .build();

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(-8.49)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.save(game))
                .thenReturn(game);

        MvcResult response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getGameTest() throws Exception {
        List<Game> expectedGame = new ArrayList<Game>();
        Game Game1 = Game.builder().name("TestGame1").build();

        expectedGame.add(Game1);
        when(gameRepository.findAll()).thenReturn(expectedGame);
        MvcResult response = mockMvc.perform(get("/api/game/all").contentType("application/json"))
                .andExpect(status().isOk()).andReturn();

        verify(gameRepository, times(1)).findAll();

        String responseString = response.getResponse().getContentAsString();
        List<Game> actualGame = objectMapper.readValue(responseString, new TypeReference<List<Game>>() {
        });
        assertEquals(actualGame, expectedGame);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_setsCourseId() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(1.25)
                .sellingFee(2.50)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .courseId(5L)
                .build();

        // A distinct object instance from the one that will be saved, so
        // that the courseId assertion below cannot trivially pass by
        // comparing the mutable "existing" object to itself.
        Game existing = Game.builder()
                .id(0L)
                .name("Jackson's Game")
                .cowPrice(500.99)
                .purchaseFee(0)
                .sellingFee(0)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .courseId(null)
                .build();

        when(gameRepository.findById(0L)).thenReturn(Optional.of(existing));

        String requestBody = objectMapper.writeValueAsString(parameters);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isNoContent());

        ArgumentCaptor<Game> captor = ArgumentCaptor.forClass(Game.class);
        verify(gameRepository, times(1)).save(captor.capture());
        assertEquals(5L, captor.getValue().getCourseId());
        assertEquals(1.25, captor.getValue().getPurchaseFee());
        assertEquals(2.50, captor.getValue().getSellingFee());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .showChat(true)
                .degradationRate(50.0)
                .showLeaderboard(true)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant.name())
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear.name())
                .hidden(false)
                .build();

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .showChat(true)
                .degradationRate(50.0)
                .showLeaderboard(true)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
                .hidden(false)
                .ownerId(1L) // whoever is logged in
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.save(game))
                .thenReturn(game);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isCreated());

        verify(gameRepository, times(1)).save(game);
                when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        // When we look up the game it should have the values from "before" the update
        when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        parameters.setMilkPrice(parameters.getMilkPrice() + 3.00);
        game.setMilkPrice(parameters.getMilkPrice());
        parameters.setDegradationRate(parameters.getDegradationRate() + 1.00);
        game.setDegradationRate(parameters.getDegradationRate());
        parameters.setShowLeaderboard(false);
        game.setShowLeaderboard(parameters.getShowLeaderboard());
        parameters.setShowChat(false);
        game.setShowChat(parameters.getShowChat());
        parameters.setCapacityPerUser(12);
        game.setCapacityPerUser(parameters.getCapacityPerUser());
        parameters.setCarryingCapacity(123);
        game.setCarryingCapacity(parameters.getCarryingCapacity());
        parameters.setAboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear.name());
        game.setAboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear);
        parameters.setBelowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Noop.name());
        game.setBelowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Noop);

        parameters.setHidden(true);
        game.setHidden(parameters.isHidden());

        parameters.setCourseId(5L);
        game.setCourseId(parameters.getCourseId());

        requestBody = objectMapper.writeValueAsString(parameters);

        // When we save the game, it should be the values from after the update.
        when(gameRepository.save(game))
                .thenReturn(game);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isNoContent());

        verify(gameRepository, times(1)).save(game);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_withNoCowHealthUpdateStrategy() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(true)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .build();

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(true)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
                .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
                .hidden(false)
                .build();

        var objectMapperWithoutNulls = objectMapper.copy()
                .setSerializationInclusion(JsonInclude.Include.NON_NULL);
        String requestBody = objectMapperWithoutNulls.writeValueAsString(parameters);

        when(gameRepository.save(game))
                .thenReturn(game);
        when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isNoContent());

        verify(gameRepository, times(1)).save(game);

        assertEquals(CowHealthUpdateStrategies.Constant, game.getAboveCapacityHealthUpdateStrategy());
        assertEquals(CowHealthUpdateStrategies.Linear, game.getBelowCapacityHealthUpdateStrategy());
    }


    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_withDegradationRate_Zero() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(8.49)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .build();

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(8.49)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .ownerId(1L) // whoever is logged in
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.save(game))
                .thenReturn(game);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isCreated());

        verify(gameRepository, times(1)).save(game);

        parameters.setMilkPrice(parameters.getMilkPrice() + 3.00);
        game.setMilkPrice(parameters.getMilkPrice());
        parameters.setDegradationRate(0);
        game.setDegradationRate(parameters.getDegradationRate());
        parameters.setCapacityPerUser(10);
        game.setCapacityPerUser(parameters.getCapacityPerUser());
        parameters.setCarryingCapacity(123);
        game.setCarryingCapacity(parameters.getCarryingCapacity());

        requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        when(gameRepository.save(game))
                .thenReturn(game);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isNoContent());

        verify(gameRepository, times(1)).save(game);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_withIllegalDegradationRate() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(8.49)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .build();

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(8.49)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(false)
                .ownerId(1L) // whoever is logged in
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.save(game))
                .thenReturn(game);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isCreated());

        verify(gameRepository, times(1)).save(game);

        parameters.setDegradationRate(-10);
        game.setDegradationRate(parameters.getDegradationRate());

        requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        when(gameRepository.save(game))
                .thenReturn(game);

        MvcResult response = mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_hiddenCanBeToggled() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(8.49)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(true)
                .build();

        Game game = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(8.49)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100)
                .hidden(true)
                .ownerId(1L) // whoever is logged in
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.save(game))
                .thenReturn(game);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isCreated());

        verify(gameRepository, times(1)).save(game);

        assertEquals(true, game.isHidden());
        parameters.setHidden(false);
        game.setHidden(parameters.isHidden());

        requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        when(gameRepository.save(game))
                .thenReturn(game);

        mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isNoContent()).andReturn();

        assertEquals(false, game.isHidden());
        verify(gameRepository, times(1)).save(game);
    }

    // This common SHOULD be in the repository
    @WithMockUser(roles = {"USER"})
    @Test
    public void getGameByIdTest_valid() throws Exception {
        Game Game1 = Game.builder()
                .name("TestGame2")
                .id(18L)
                .build();

        when(gameRepository.findById(eq(18L))).thenReturn(Optional.of(Game1));

        MvcResult response = mockMvc.perform(get("/api/game?id=18"))
                .andExpect(status().isOk()).andReturn();

        verify(gameRepository, times(1)).findById(eq(18L));
        String expectedJson = mapper.writeValueAsString(Game1);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    // This game SHOULD be in the repository
    @WithMockUser(roles = {"USER"})
    @Test
    public void getGamePlusByIdTest_valid() throws Exception {
        Game game1 = Game.builder()
                .name("TestGame2")
                .id(18L)
                .build();
        GamePlus gamePlus = GamePlus.builder()
                .game(game1)
                .totalCows(5)
                .totalUsers(2)
                .build();
                
        when(gameRepository.findById(eq(18L))).thenReturn(Optional.of(game1));
        when(gameRepository.getNumCows(18L)).thenReturn(Optional.of(5));
        when(gameRepository.getNumUsers(18L)).thenReturn(Optional.of(2));
        when(gamePlusBuilderService.toGamePlus(eq(game1))).thenReturn(gamePlus);

        MvcResult response = mockMvc.perform(get("/api/game/plus?id=18"))
                .andExpect(status().isOk()).andReturn();

        verify(gameRepository, times(1)).findById(eq(18L));
        String expectedJson = mapper.writeValueAsString(gamePlus);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    // This common SHOULD NOT be in the repository
    @WithMockUser(roles = {"USER"})
    @Test
    public void getGameByIdTest_invalid() throws Exception {

        when(gameRepository.findById(eq(18L))).thenReturn(Optional.empty());

        MvcResult response = mockMvc.perform(get("/api/game?id=18"))
                .andExpect(status().is(404)).andReturn();

        verify(gameRepository, times(1)).findById(eq(18L));

        Map<String, Object> responseMap = responseToJson(response);

        assertEquals(responseMap.get("message"), "Game with id 18 not found");
        assertEquals(responseMap.get("type"), "EntityNotFoundException");
    }

    // This game SHOULD NOT be in the repository
    @WithMockUser(roles = {"USER"})
    @Test
    public void getGamePlusByIdTest_invalid() throws Exception {                
        when(gameRepository.findById(eq(18L))).thenReturn(Optional.empty());

        MvcResult response = mockMvc.perform(get("/api/game/plus?id=18"))
                .andExpect(status().is(404)).andReturn();

        verify(gameRepository, times(1)).findById(eq(18L));

        Map<String, Object> responseMap = responseToJson(response);

        assertEquals(responseMap.get("message"), "Game with id 18 not found");
        assertEquals(responseMap.get("type"), "EntityNotFoundException");
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getHealthUpdateStrategiesTest() throws Exception {
        var response = mockMvc.perform(
                get("/api/game/all-health-update-strategies")
        ).andExpect(status().isOk()).andReturn();

        var expected = HealthUpdateStrategyList.create();
        var actual = mapper.readValue(response.getResponse().getContentAsString(), HealthUpdateStrategyList.class);
        assertEquals(expected, actual);

    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void joinGameTest() throws Exception {

        Game c = Game.builder()
                .id(2L)
                .name("Example Game")
                .build();

        Farmer uc = Farmer.builder()
                .user(currentUserService.getUser())
                .game(c)
                .username("Fake user")
                .totalWealth(0)
                .numOfCows(0)
                .cowHealth(100)
                .build();

        

        
        when(farmerRepository.findByGameIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        when(farmerRepository.save(eq(uc))).thenReturn(uc);
        when(gameRepository.findById(eq(2L))).thenReturn(Optional.of(c));

        MvcResult response = mockMvc
                .perform(post("/api/game/join?gameId=2").with(csrf()))
                .andExpect(status().isOk()).andReturn();

        verify(farmerRepository, times(1)).findByGameIdAndUserId(2L, 1L);
        verify(farmerRepository, times(1)).save(uc);

        
        String responseString = response.getResponse().getContentAsString();
        String cAsJson = mapper.writeValueAsString(c);

        assertEquals(responseString, cAsJson);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void already_joined_common_test() throws Exception {

        Game c = Game.builder()
                .id(2L)
                .name("Example Game")
                .build();

        Farmer uc = Farmer.builder()
                .user(currentUserService.getUser())
                .game(c)
                .username("1L")
                .totalWealth(0)
                .numOfCows(1)
                .build();

        String requestBody = mapper.writeValueAsString(uc);

        // Instead of returning empty, we instead say that it already exists. We
        // shouldn't create a new entry.
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(uc));
        when(farmerRepository.save(eq(uc))).thenReturn(uc);

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.of(c));

        MvcResult response = mockMvc
                .perform(post("/api/game/join?gameId=2").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8").content(requestBody))
                .andExpect(status().isOk()).andReturn();

        verify(farmerRepository, times(1)).findByGameIdAndUserId(2L, 1L);

        String responseString = response.getResponse().getContentAsString();
        String cAsJson = mapper.writeValueAsString(c);

        assertEquals(responseString, cAsJson);
    }


    @WithMockUser(roles = {"USER"})
    @Test
    public void join_when_game_with_id_does_not_exist() throws Exception {

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.empty());

        MvcResult response = mockMvc
                .perform(post("/api/game/join?gameId=2").with(csrf()))
                .andExpect(status().is(404)).andReturn();

        verify(gameRepository, times(1)).findById(eq(2L));

        Map<String, Object> responseMap = responseToJson(response);

        assertEquals(responseMap.get("message"), "Game with id 2 not found");
        assertEquals(responseMap.get("type"), "EntityNotFoundException");
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void join_denied_when_game_is_hidden() throws Exception {

        Game c = Game.builder()
                .id(2L)
                .name("Hidden Game")
                .hidden(true)
                .build();

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.of(c));

        MvcResult response = mockMvc
                .perform(post("/api/game/join?gameId=2").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        verify(gameRepository, times(1)).findById(eq(2L));
        verify(farmerRepository, times(0)).findByGameIdAndUserId(anyLong(), anyLong());
        verify(farmerRepository, times(0)).save(any());

        Map<String, Object> responseMap = responseToJson(response);
        assertEquals("GameHiddenException", responseMap.get("type"));
        assertEquals("Game with id 2 is hidden", responseMap.get("message"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void join_denied_when_user_not_eligible_for_course_linked_game() throws Exception {

        User currentUser = currentUserService.getUser();

        Game c = Game.builder()
                .id(2L)
                .name("Course Linked Game")
                .courseId(5L)
                .build();

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.of(c));
        when(courseAccessService.isEligibleForGame(eq(currentUser), eq(c))).thenReturn(false);

        MvcResult response = mockMvc
                .perform(post("/api/game/join?gameId=2").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        verify(courseAccessService, times(1)).isEligibleForGame(currentUser, c);
        verify(farmerRepository, times(0)).save(any());

        Map<String, Object> responseMap = responseToJson(response);
        assertEquals("CourseAccessDeniedException", responseMap.get("type"));
        assertEquals(
                "You are not enrolled in the course required to join game with id 2",
                responseMap.get("message"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void join_allowed_when_user_eligible_for_course_linked_game() throws Exception {

        User currentUser = currentUserService.getUser();

        Game c = Game.builder()
                .id(2L)
                .name("Course Linked Game")
                .courseId(5L)
                .build();

        Farmer uc = Farmer.builder()
                .user(currentUser)
                .game(c)
                .username("Fake user")
                .totalWealth(0)
                .numOfCows(0)
                .cowHealth(100)
                .build();

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.of(c));
        when(courseAccessService.isEligibleForGame(eq(currentUser), eq(c))).thenReturn(true);
        when(farmerRepository.findByGameIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        when(farmerRepository.save(eq(uc))).thenReturn(uc);

        MvcResult response = mockMvc
                .perform(post("/api/game/join?gameId=2").with(csrf()))
                .andExpect(status().isOk()).andReturn();

        verify(courseAccessService, times(1)).isEligibleForGame(currentUser, c);
        verify(farmerRepository, times(1)).save(uc);

        String responseString = response.getResponse().getContentAsString();
        String cAsJson = mapper.writeValueAsString(c);
        assertEquals(responseString, cAsJson);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void join_does_not_check_course_eligibility_when_game_has_no_course() throws Exception {

        Game c = Game.builder()
                .id(2L)
                .name("Example Game")
                .build();

        Farmer uc = Farmer.builder()
                .user(currentUserService.getUser())
                .game(c)
                .username("Fake user")
                .totalWealth(0)
                .numOfCows(0)
                .cowHealth(100)
                .build();

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.of(c));
        when(farmerRepository.findByGameIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
        when(farmerRepository.save(eq(uc))).thenReturn(uc);

        mockMvc.perform(post("/api/game/join?gameId=2").with(csrf()))
                .andExpect(status().isOk());

        verify(courseAccessService, times(0)).isEligibleForGame(any(), any());
    }

    // Consent decisions (#443)

    @WithMockUser(roles = {"USER"})
    @Test
    public void a_player_cannot_join_a_game_before_deciding_about_its_consent_briefing() throws Exception {
        Game game = Game.builder().id(2L).name("Chem Cows").consentBriefingId(7L).build();
        when(gameRepository.findById(2L)).thenReturn(Optional.of(game));
        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.empty());
        when(consentDecisionService.hasDecided(currentUserService.getUser(), game)).thenReturn(false);

        MvcResult response = mockMvc.perform(post("/api/game/join?gameId=2").with(csrf()))
                .andExpect(status().isBadRequest()).andReturn();

        Map<String, Object> json = responseToJson(response);
        assertEquals("ConsentDecisionRequiredException", json.get("type"));
        assertEquals("Game \"Chem Cows\" asks whether your data may be used for research."
                + " Read its consent briefing and decide, yes or no, before you join.", json.get("message"));
        verify(farmerRepository, never()).save(any());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void a_player_who_is_already_in_the_game_is_not_asked_to_decide_when_joining_again() throws Exception {
        Game game = Game.builder().id(2L).name("Chem Cows").consentBriefingId(7L).build();
        when(gameRepository.findById(2L)).thenReturn(Optional.of(game));
        when(farmerRepository.findByGameIdAndUserId(2L, 1L))
                .thenReturn(Optional.of(Farmer.builder().game(game).build()));

        mockMvc.perform(post("/api/game/join?gameId=2").with(csrf())).andExpect(status().isOk());

        verify(consentDecisionService, never()).hasDecided(any(), any());
        verify(farmerRepository, never()).save(any());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getMyCourseIdsTest() throws Exception {

        User currentUser = currentUserService.getUser();

        List<Long> expectedCourseIds = List.of(5L, 6L);
        when(courseAccessService.getCourseIdsForUser(currentUser)).thenReturn(expectedCourseIds);

        MvcResult response = mockMvc.perform(get("/api/game/mycourses"))
                .andExpect(status().isOk()).andReturn();

        verify(courseAccessService, times(1)).getCourseIdsForUser(currentUser);
        String expectedJson = mapper.writeValueAsString(expectedCourseIds);
        String responseString = response.getResponse().getContentAsString();
        assertEquals(expectedJson, responseString);
    }

    @Test
    public void logged_out_users_cannot_get_my_course_ids() throws Exception {
        mockMvc.perform(get("/api/game/mycourses"))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void deleteGame_test_admin_exists() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");

        Game c = Game.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(someTime)
                .lastDate(someLaterTime)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();

        Farmer uc1 = Farmer.builder()
                .user(currentUserService.getUser())
                .game(c)
                .username("1L")
                .totalWealth(0)
                .numOfCows(1)
                .build();

        Farmer uc2 = Farmer.builder()
                .user(currentUserService.getUser())
                .game(c)
                .username("3L")
                .totalWealth(0)
                .numOfCows(1)
                .build();

        List<Farmer> farmer = new ArrayList<>();
        farmer.add(uc1);
        farmer.add(uc2);

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.of(c));
        when(farmerRepository.findByGameId(2L)).thenReturn(farmer);
        doNothing().when(gameRepository).deleteById(2L);

        MvcResult response = mockMvc.perform(
                        delete("/api/game?id=2")
                                .with(csrf()))
                .andExpect(status().is(200)).andReturn();

        verify(gameRepository, times(1)).findForUpdate(2L);
        verify(gameRepository, times(1)).deleteById(2L);

        verify(farmerRepository, times(1)).findByGameId(2L);
        verify(farmerRepository, times(1)).delete(uc1);
        verify(farmerRepository, times(1)).delete(uc2);

        String responseString = response.getResponse().getContentAsString();

        String expectedString = "{\"message\":\"game with id 2 deleted\"}";

        assertEquals(expectedString, responseString);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void deleteGame_test_admin_nonexists() throws Exception {

        when(gameRepository.findById(eq(2L))).thenReturn(Optional.empty());

        MvcResult response = mockMvc.perform(
                        delete("/api/game?id=2")
                                .with(csrf()))
                .andExpect(status().is(404)).andReturn();
        verify(gameRepository, times(1)).findById(2L);


        String expectedString = "{\"message\":\"Game with id 2 not found\",\"type\":\"EntityNotFoundException\"}";

        Map<String, Object> expectedJson = mapper.readValue(expectedString, new TypeReference<Map<String, Object>>() {
        });
        Map<String, Object> jsonResponse = responseToJson(response);
        assertEquals(expectedJson, jsonResponse);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void deleteUserFromGameTest() throws Exception {
        Game c = Game.builder()
        .id(2L)
        .name("Example Game")
        .build();

        Farmer uc = Farmer.builder()
                .user(currentUserService.getUser())
                .game(Game.builder().id(1).build())
                .username("1L")
                .totalWealth(0)
                .numOfCows(1)
                .build();


        String requestBody = mapper.writeValueAsString(uc);

        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.of(uc));
        when(gameRepository.findById(2L)).thenReturn(Optional.of(c));
        when(gameRepository.getNumUsers(2L)).thenReturn(Optional.of(0));

        MvcResult response = mockMvc
                .perform(delete("/api/game/2/users/1").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8").content(requestBody))
                .andExpect(status().is(200)).andReturn();

        verify(farmerRepository, times(1)).findByGameIdAndUserId(2L, 1L);
        verify(farmerRepository, times(1)).delete(uc);

        String responseString = response.getResponse().getContentAsString();
        String expectedString = "{\"message\":\"user with id 1 deleted from game with id 2, 0 users remain\"}";

        assertEquals(responseString, expectedString);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void deleteUserFromGame_when_not_joined() throws Exception {


        when(farmerRepository.findByGameIdAndUserId(2L, 1L)).thenReturn(Optional.empty());

        mockMvc
                .perform(delete("/api/game/2/users/1").with(csrf()))
                .andExpect(status().is(404)).andReturn();
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getGamePlusTest() throws Exception {
        List<Game> expectedGame = new ArrayList<>();
        Game Game1 = Game.builder().name("TestGame1").id(1L).build();
        expectedGame.add(Game1);

        List<GamePlus> expectedGamePlus = new ArrayList<>();
        GamePlus GamePlus1 = GamePlus.builder()
                .game(Game1)
                .totalCows(50)
                .totalUsers(20)
                .build();

        expectedGamePlus.add(GamePlus1);
        when(gameRepository.findAll()).thenReturn(expectedGame);
        when(gameRepository.getNumCows(1L)).thenReturn(Optional.of(50));
        when(gameRepository.getNumUsers(1L)).thenReturn(Optional.of(20));
        when(gamePlusBuilderService.convertToGamePlus(eq(expectedGame))).thenReturn(expectedGamePlus);
        MvcResult response = mockMvc.perform(get("/api/game/allplus").contentType("application/json"))
                .andExpect(status().isOk()).andReturn();

        verify(gameRepository, times(1)).findAll();

        String responseString = response.getResponse().getContentAsString();
        List<GamePlus> actualGamePlus = objectMapper.readValue(responseString,
                new TypeReference<List<GamePlus>>() {
                });
        assertEquals(actualGamePlus, expectedGamePlus);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getGamePlusTest_returnsGameSortedNewestFirst() throws Exception {
        Game game1 = Game.builder().name("TestGame1").id(1L).build();
        Game game3 = Game.builder().name("TestGame3").id(3L).build();
        Game game2 = Game.builder().name("TestGame2").id(2L).build();

        List<Game> unsortedGame = new ArrayList<>(List.of(game1, game3, game2));
        List<Game> sortedGame = new ArrayList<>(List.of(game3, game2, game1));

        List<GamePlus> expectedGamePlus = new ArrayList<>(List.of(
                GamePlus.builder().game(game3).totalCows(30).totalUsers(3).build(),
                GamePlus.builder().game(game2).totalCows(20).totalUsers(2).build(),
                GamePlus.builder().game(game1).totalCows(10).totalUsers(1).build()));

        when(gameRepository.findAll()).thenReturn(unsortedGame);
        when(gamePlusBuilderService.convertToGamePlus(eq(sortedGame))).thenReturn(expectedGamePlus);

        MvcResult response = mockMvc.perform(get("/api/game/allplus").contentType("application/json"))
                .andExpect(status().isOk()).andReturn();

        String responseString = response.getResponse().getContentAsString();
        List<GamePlus> actualGamePlus = objectMapper.readValue(responseString,
                new TypeReference<List<GamePlus>>() {
                });
        assertEquals(expectedGamePlus, actualGamePlus);
        List<Long> actualIds = actualGamePlus.stream().map((cp) -> cp.getGame().getId()).toList();
        assertEquals(List.of(3L, 2L, 1L), actualIds);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_withIllegalParameters() throws Exception {
        // name is empty
        CreateGameParams parameters = CreateGameParams.builder()
                .name("")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        MvcResult response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();
        
        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Cow price is < 0.01
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(0.009)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();
        
        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Milk price is < 0.01
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(0.009)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();

        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();
        
        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Starting balance is < 0
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(-1.0)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();
        
        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();
        
        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Carrying capacity is < 1
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(0)
                .build();

        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
    }
    
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_withBoundaryParameters() throws Exception {
        // We're using boundary values, so we expect these to work
        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(0.01)
                .milkPrice(0.01)
                .startingBalance(0.0)
                .startingDate(LocalDateTime.parse("2022-03-05T15:50:10"))
                .lastDate(LocalDateTime.parse("2022-07-05T15:50:10"))
                .degradationRate(0.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(1)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        MvcResult response = mockMvc
                .perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isOk()).andReturn();

        verify(gameRepository, times(1)).save(any(Game.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void UpdateGameTest_withIllegalParameters() throws Exception {
        // we first create a game to update
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");
        Game game = Game.builder()
        .name("Jackson's Game")
        .cowPrice(500.99)
        .milkPrice(8.99)
        .startingBalance(1020.10)
        .startingDate(someTime)
        .lastDate(someLaterTime)
        .degradationRate(50.0)
        .showLeaderboard(false)
        .showChat(false)
        .carryingCapacity(100)
        .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
        .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
        .build();

        when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        // name is empty
        CreateGameParams parameters = CreateGameParams.builder()
                .name("")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        MvcResult response = mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();
        
        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Cow price is < 0.01
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(0.009)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();

        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Milk price is < 0.01
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(0.009)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();

        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Starting balance is < 0
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(-1.0)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(100)
                .build();

        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());

        // Carrying capacity is < 1
        parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(0)
                .build();

        requestBody = objectMapper.writeValueAsString(parameters);

        response = mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest()).andReturn();

        assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
    }


    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void UpdateGameTest_withBoundaryParameters() throws Exception {
        // we first create a game to update
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");
        Game game = Game.builder()
        .name("Jackson's Game")
        .cowPrice(500.99)
        .milkPrice(8.99)
        .startingBalance(1020.10)
        .startingDate(someTime)
        .lastDate(someLaterTime)
        .degradationRate(50.0)
        .showLeaderboard(false)
        .showChat(false)
        .carryingCapacity(100)
        .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
        .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
        .build();

        when(gameRepository.findById(0L))
                .thenReturn(Optional.of(game));

        // We're using boundary values, so we expect these to work
        CreateGameParams parameters = CreateGameParams.builder()
                .name("Jackson's Game")
                .cowPrice(0.01)
                .milkPrice(0.01)
                .startingBalance(0.0)
                .startingDate(LocalDateTime.parse("2022-03-05T15:50:10"))
                .lastDate(LocalDateTime.parse("2022-07-05T15:50:10"))
                .degradationRate(0.0)
                .showLeaderboard(false)
                .showChat(false)
                .carryingCapacity(1)
                .build();

        String requestBody = objectMapper.writeValueAsString(parameters);

        MvcResult response = mockMvc
                .perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isNoContent()).andReturn();

        verify(gameRepository, times(1)).save(any(Game.class));
        
    }


    @WithMockUser(roles = {"USER"})
    @Test void test_capacity_with_lower_per_user() throws Exception{
        
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");
        Game game = Game.builder()
        .name("Jackson's Game")
        .cowPrice(500.99)
        .milkPrice(8.99)
        .startingBalance(1020.10)
        .startingDate(someTime)
        .lastDate(someLaterTime)
        .degradationRate(50.0)
        .showLeaderboard(false)
        .showChat(false)
        .capacityPerUser(5)
        .carryingCapacity(10)
        .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
        .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
        .build();

        GamePlus gamePlus = GamePlus.builder().game(game).totalUsers(1).totalCows(5).build();

        assertEquals(10, gamePlus.getEffectiveCapacity());
    }

    @WithMockUser(roles = {"USER"})
    @Test void test_capacity_with_higher_per_user() throws Exception{
        
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        LocalDateTime someLaterTime = LocalDateTime.parse("2022-07-05T15:50:10");
        Game game = Game.builder()
        .name("Jackson's Game")
        .cowPrice(500.99)
        .milkPrice(8.99)
        .startingBalance(1020.10)
        .startingDate(someTime)
        .lastDate(someLaterTime)
        .degradationRate(50.0)
        .showLeaderboard(false)
        .showChat(false)
        .capacityPerUser(50)
        .carryingCapacity(10)
        .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Constant)
        .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
        .build();

        GamePlus gamePlus = GamePlus.builder().game(game).totalUsers(2).totalCows(5).build();

        assertEquals(100, gamePlus.getEffectiveCapacity());
    }

    // Three farmers whose cows are not in order, and the game they are in.
    private void setUpNumCows(boolean showDashboard, boolean showHistogram) {
        Game game = Game.builder().id(1L).name("Test Game")
                .showLeaderboard(showDashboard).showHistogramSection(showHistogram).build();
        Farmer own = Farmer.builder().game(game).numOfCows(7).build();
        when(farmerLookupService.getOwnFarmer(any(User.class), eq(1L))).thenReturn(own);
        when(farmerRepository.findByGameId(eq(1L))).thenReturn(List.of(
                own,
                Farmer.builder().game(game).numOfCows(12).build(),
                Farmer.builder().game(game).numOfCows(3).build()));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getNumCowsForGameId_player_gets_sorted_numbers_when_the_histogram_is_shown() throws Exception {
        setUpNumCows(true, true);
        User user = currentUserService.getCurrentUser().getUser();

        MvcResult response = mockMvc.perform(get("/api/game/numcows?gameId=1"))
                .andExpect(status().isOk()).andReturn();

        // Not 7, 12, 3: that order would show which number belongs to which farmer
        assertEquals("[3,7,12]", response.getResponse().getContentAsString());
        verify(farmerLookupService, times(1)).getOwnFarmer(eq(user), eq(1L));
    }

    @WithMockUser(roles = {"USER"})
    @ParameterizedTest
    @CsvSource({"false,true", "true,false", "false,false"})
    public void getNumCowsForGameId_player_is_refused_when_the_histogram_is_not_shown(
            boolean showDashboard, boolean showHistogram) throws Exception {
        setUpNumCows(showDashboard, showHistogram);

        MvcResult response = mockMvc.perform(get("/api/game/numcows?gameId=1"))
                .andExpect(status().isForbidden()).andReturn();

        assertEquals("", response.getResponse().getContentAsString());
        verify(farmerRepository, times(0)).findByGameId(anyLong());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getNumCowsForGameId_user_who_is_not_in_the_game_gets_nothing() throws Exception {
        when(farmerLookupService.getOwnFarmer(any(User.class), eq(1L)))
                .thenThrow(new EntityNotFoundException(Farmer.class, "gameId", 1L, "userId", 1L));

        mockMvc.perform(get("/api/game/numcows?gameId=1")).andExpect(status().isNotFound());

        verify(farmerRepository, times(0)).findByGameId(anyLong());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getNumCowsForGameId_user_who_is_no_longer_on_the_roster_is_refused() throws Exception {
        when(farmerLookupService.getOwnFarmer(any(User.class), eq(1L)))
                .thenThrow(new NotEnrolledInCourseAssociatedWithGameException());

        mockMvc.perform(get("/api/game/numcows?gameId=1")).andExpect(status().isForbidden());

        verify(farmerRepository, times(0)).findByGameId(anyLong());
    }

    @WithMockUser(roles = {"USER", "ADMIN"})
    @Test
    public void getNumCowsForGameId_admin_does_not_need_to_be_in_the_game() throws Exception {
        setUpNumCows(false, false);

        MvcResult response = mockMvc.perform(get("/api/game/numcows?gameId=1"))
                .andExpect(status().isOk()).andReturn();

        assertEquals("[3,7,12]", response.getResponse().getContentAsString());
        verify(farmerLookupService, times(0)).getOwnFarmer(any(), any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateDashboardSettings_admin_ok() throws Exception {
        Game existing = Game.builder()
                .id(5L)
                .name("Test Game")
                .showLeaderboard(false)
                .showOverviewSection(true)
                .showCowsPerFarmerSection(false)
                .showCapacitySection(true)
                .showHistogramSection(true)
                .showTrendsSection(false)
                .showHealthSection(true)
                .showTotalCowsSection(false)
                .showCapacityOverTimeSection(true)
                .showFarmerLeaderboardSection(true)
                .build();

        Game updated = Game.builder()
                .id(5L)
                .name("Test Game")
                .showLeaderboard(true)
                .showOverviewSection(false)
                .showCowsPerFarmerSection(true)
                .showCapacitySection(false)
                .showHistogramSection(false)
                .showTrendsSection(true)
                .showHealthSection(false)
                .showTotalCowsSection(true)
                .showCapacityOverTimeSection(false)
                .showFarmerLeaderboardSection(true) // not a setting, so it does not change
                .build();

        DashboardSettingsParams params = DashboardSettingsParams.builder()
                .showLeaderboard(true)
                .showOverviewSection(false)
                .showCowsPerFarmerSection(true)
                .showCapacitySection(false)
                .showHistogramSection(false)
                .showTrendsSection(true)
                .showHealthSection(false)
                .showTotalCowsSection(true)
                .showCapacityOverTimeSection(false)
                .build();

        when(gameRepository.findById(eq(5L))).thenReturn(Optional.of(existing));
        when(gameRepository.save(eq(updated))).thenReturn(updated);

        String requestBody = objectMapper.writeValueAsString(params);

        MvcResult response = mockMvc
                .perform(put("/api/game/dashboardSettings?id=5").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isOk()).andReturn();

        verify(gameRepository, times(1)).findById(eq(5L));
        verify(gameRepository, times(1)).save(eq(updated));

        String responseString = response.getResponse().getContentAsString();
        Game actual = objectMapper.readValue(responseString, Game.class);
        assertEquals(updated, actual);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateDashboardSettings_not_found() throws Exception {
        DashboardSettingsParams params = DashboardSettingsParams.builder()
                .showLeaderboard(true)
                .showOverviewSection(true)
                .showCowsPerFarmerSection(true)
                .showCapacitySection(true)
                .showHistogramSection(true)
                .showTrendsSection(true)
                .showHealthSection(true)
                .showTotalCowsSection(true)
                .showCapacityOverTimeSection(true)
                .build();

        when(gameRepository.findById(eq(99L))).thenReturn(Optional.empty());

        String requestBody = objectMapper.writeValueAsString(params);

        mockMvc
                .perform(put("/api/game/dashboardSettings?id=99").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isNotFound());

        verify(gameRepository, times(1)).findById(eq(99L));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void updateDashboardSettings_non_admin_forbidden() throws Exception {
        DashboardSettingsParams params = DashboardSettingsParams.builder().build();
        String requestBody = objectMapper.writeValueAsString(params);

        mockMvc
                .perform(put("/api/game/dashboardSettings?id=5").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().is(403));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getGameTimeSeries_user_ok_multiple_stats() throws Exception {
        GameStats earlier = GameStats.builder()
                .gameId(9L)
                .numCows(10)
                .avgHealth(80.5)
                .effectiveCapacity(15)
                .createDate(Instant.parse("2024-01-01T00:00:00Z"))
                .build();

        GameStats later = GameStats.builder()
                .gameId(9L)
                .numCows(12)
                .avgHealth(75.0)
                .effectiveCapacity(18)
                .createDate(Instant.parse("2024-01-02T00:00:00Z"))
                .build();

        when(gameStatsRepository.findAllByGameId(eq(9L))).thenReturn(List.of(later, earlier));

        MvcResult response = mockMvc.perform(get("/api/game/timeseries?commonId=9"))
                .andExpect(status().isOk()).andReturn();

        verify(gameStatsRepository, times(1)).findAllByGameId(eq(9L));

        String responseString = response.getResponse().getContentAsString();
        List<Map<String, Object>> actual = objectMapper.readValue(responseString, new TypeReference<List<Map<String, Object>>>() {});

        List<Map<String, Object>> expected = List.of(
                Map.of(
                        "name", "Health",
                        "color", "#0088FE",
                        "percentage", true,
                        "values", List.of(
                                Map.of("date", "2024-01-01T00:00:00Z", "value", 80.5),
                                Map.of("date", "2024-01-02T00:00:00Z", "value", 75.0))),
                Map.of(
                        "name", "Total Cows",
                        "color", "#FF8042",
                        "values", List.of(
                                Map.of("date", "2024-01-01T00:00:00Z", "value", 10),
                                Map.of("date", "2024-01-02T00:00:00Z", "value", 12))),
                Map.of(
                        "name", "Effective Capacity",
                        "color", "#00C49F",
                        "values", List.of(
                                Map.of("date", "2024-01-01T00:00:00Z", "value", 15),
                                Map.of("date", "2024-01-02T00:00:00Z", "value", 18))));

        assertEquals(expected, actual);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void getGameTimeSeries_user_ok() throws Exception {
        when(gameStatsRepository.findAllByGameId(eq(9L))).thenReturn(new ArrayList<>());

        mockMvc.perform(get("/api/game/timeseries?commonId=9"))
                .andExpect(status().isOk()).andReturn();
    }

    private CreateGameParams.CreateGameParamsBuilder validParamsBuilder() {
        return CreateGameParams.builder()
                .name("Test Game")
                .cowPrice(500.99)
                .milkPrice(8.99)
                .startingBalance(1020.10)
                .startingDate(LocalDateTime.parse("2022-03-05T15:50:10"))
                .lastDate(LocalDateTime.parse("2022-07-05T15:50:10"))
                .degradationRate(50.0)
                .showLeaderboard(false)
                .showChat(false)
                .capacityPerUser(10)
                .carryingCapacity(100);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_rejectsNegativeTransactionFees() throws Exception {
        List<CreateGameParams> invalidGames = List.of(
                validParamsBuilder().purchaseFee(-0.01).build(),
                validParamsBuilder().sellingFee(-0.01).build());
        List<String> expectedMessages = List.of(
                "Purchase Fee cannot be negative",
                "Selling Fee cannot be negative");

        for (int i = 0; i < invalidGames.size(); i++) {
            String requestBody = objectMapper.writeValueAsString(invalidGames.get(i));

            MvcResult response = mockMvc.perform(post("/api/game/new").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .characterEncoding("utf-8")
                            .content(requestBody))
                    .andExpect(status().isBadRequest())
                    .andReturn();

            assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
            assertEquals(expectedMessages.get(i), response.getResolvedException().getMessage());
        }

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_rejectsNegativeTransactionFees() throws Exception {
        List<CreateGameParams> invalidGames = List.of(
                validParamsBuilder().purchaseFee(-0.01).build(),
                validParamsBuilder().sellingFee(-0.01).build());
        List<String> expectedMessages = List.of(
                "Purchase Fee cannot be negative",
                "Selling Fee cannot be negative");

        when(gameRepository.findById(0L)).thenReturn(Optional.empty());

        for (int i = 0; i < invalidGames.size(); i++) {
            String requestBody = objectMapper.writeValueAsString(invalidGames.get(i));

            MvcResult response = mockMvc.perform(put("/api/game/update?id=0").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .characterEncoding("utf-8")
                            .content(requestBody))
                    .andExpect(status().isBadRequest())
                    .andReturn();

            assertInstanceOf(IllegalArgumentException.class, response.getResolvedException());
            assertEquals(expectedMessages.get(i), response.getResolvedException().getMessage());
        }

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_startingDateMissing_badRequest() throws Exception {
        CreateGameParams parameters = validParamsBuilder().startingDate(null).build();
        String requestBody = objectMapper.writeValueAsString(parameters);

        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_lastDateMissing_badRequest() throws Exception {
        CreateGameParams parameters = validParamsBuilder().lastDate(null).build();
        String requestBody = objectMapper.writeValueAsString(parameters);

        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_lastDateEqualsStartingDate_badRequest() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        CreateGameParams parameters = validParamsBuilder()
                .startingDate(someTime).lastDate(someTime).build();
        String requestBody = objectMapper.writeValueAsString(parameters);

        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void createGameTest_lastDateBeforeStartingDate_badRequest() throws Exception {
        CreateGameParams parameters = validParamsBuilder()
                .startingDate(LocalDateTime.parse("2022-07-05T15:50:10"))
                .lastDate(LocalDateTime.parse("2022-03-05T15:50:10"))
                .build();
        String requestBody = objectMapper.writeValueAsString(parameters);

        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_startingDateMissing_badRequest() throws Exception {
        CreateGameParams parameters = validParamsBuilder().startingDate(null).build();
        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.findById(eq(0L))).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_lastDateMissing_badRequest() throws Exception {
        CreateGameParams parameters = validParamsBuilder().lastDate(null).build();
        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.findById(eq(0L))).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verify(gameRepository, times(0)).save(any());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void updateGameTest_lastDateNotAfterStartingDate_badRequest() throws Exception {
        LocalDateTime someTime = LocalDateTime.parse("2022-03-05T15:50:10");
        CreateGameParams parameters = validParamsBuilder()
                .startingDate(someTime).lastDate(someTime).build();
        String requestBody = objectMapper.writeValueAsString(parameters);

        when(gameRepository.findById(eq(0L))).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/game/update?id=0").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding("utf-8")
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        verify(gameRepository, times(0)).save(any());
    }

    private static final String GAME_REQUEST_WITH_AN_OWNER = """
            {
              "name": "Chem Cows", "cowPrice": 100, "milkPrice": 1, "startingBalance": 1000,
              "startingDate": "2026-01-05T00:00:00", "lastDate": "2026-03-20T00:00:00",
              "carryingCapacity": 100, "ownerId": 42
            }
            """;

    private Game savedGame() {
        ArgumentCaptor<Game> captor = ArgumentCaptor.forClass(Game.class);
        verify(gameRepository).save(captor.capture());
        assertEquals("Chem Cows", captor.getValue().getName());
        return captor.getValue();
    }

    // Since #499, an admin can choose the owner of a new game, but editing a
    // game never changes its owner (that is done on the List Games page).
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void a_new_game_gets_the_owner_that_an_admin_chooses() throws Exception {
        when(userRepository.findById(42L))
                .thenReturn(Optional.of(User.builder().id(42L).instructor(true).build()));

        mockMvc.perform(post("/api/game/new").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(GAME_REQUEST_WITH_AN_OWNER))
                .andExpect(status().isOk());

        assertEquals(42L, savedGame().getOwnerId());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void editing_a_game_does_not_change_its_owner_whatever_the_request_says() throws Exception {
        when(gameRepository.findById(9L))
                .thenReturn(Optional.of(Game.builder().id(9L).ownerId(7L).build()));

        mockMvc.perform(put("/api/game/update?id=9").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(GAME_REQUEST_WITH_AN_OWNER))
                .andExpect(status().isNoContent());

        assertEquals(7L, savedGame().getOwnerId());
    }

    @Test
    public void the_lists_that_need_no_login_do_not_mention_owners() throws Exception {
        Game game = Game.builder().id(9L).name("Chem Cows").ownerId(7L).build();
        when(gameRepository.findAll()).thenReturn(List.of(game));
        when(gamePlusBuilderService.convertToGamePlus(any()))
                .thenReturn(List.of(GamePlus.builder().game(game).totalUsers(0).build()));

        for (String url : List.of("/api/game/all", "/api/game/allplus")) {
            String response = mockMvc.perform(get(url))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertTrue(response.contains("Chem Cows"), url);
            assertFalse(response.toLowerCase().contains("owner"), url);
        }
    }
}
