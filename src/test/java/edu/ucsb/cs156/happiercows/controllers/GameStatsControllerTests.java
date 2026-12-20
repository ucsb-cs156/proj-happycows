package edu.ucsb.cs156.happiercows.controllers;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.GameStats;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Report;
import edu.ucsb.cs156.happiercows.entities.ReportLine;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.repositories.GameStatsRepository;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ReportLineRepository;
import edu.ucsb.cs156.happiercows.repositories.ReportRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.AverageCowHealthService;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import edu.ucsb.cs156.happiercows.services.GameStatsService;
import edu.ucsb.cs156.happiercows.strategies.CowHealthUpdateStrategies;

import edu.ucsb.cs156.happiercows.testconfig.TestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GameStatsController.class)
public class GameStatsControllerTests extends ControllerTestCase {

    @Autowired
    private ObjectMapper objectMapper;
        
    @MockBean
    UserRepository userRepository;
  
    @MockBean
    GameRepository gameRepository;
  
    @MockBean
    FarmerRepository farmerRepository;   

    @MockBean
    GameStatsRepository gameStatsRepository;    

    @MockBean
    AverageCowHealthService averageCowHealthService;

    // Who may manage which game is tested in GameAccessServiceTests
    @MockBean
    GameAccessService gameAccessService;


    private Game game = Game
        .builder()
        .id(17L)
        .name("test game")
        .cowPrice(10)
        .milkPrice(2)
        .startingBalance(300)
        .startingDate(LocalDateTime.parse("2022-03-05T15:50:10"))
        .showLeaderboard(true)
        .carryingCapacity(100)
        .degradationRate(0.01)
        .belowCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
        .aboveCapacityHealthUpdateStrategy(CowHealthUpdateStrategies.Linear)
        .build();

    GameStats expectedStats1 = GameStats
        .builder()
        .gameId(17L)
        .numCows(20)
        .avgHealth(10)
        .effectiveCapacity(100)
        .numFarmers(5)
        .capacityPerUser(20)
        .carryingCapacity(100)
        .createDate(Instant.parse("2004-03-11T08:00:00Z"))
        .build();

    GameStats expectedStats2 = GameStats
        .builder()
        .gameId(42L)
        .numCows(120)
        .avgHealth(20)
        .effectiveCapacity(200)
        .numFarmers(10)
        .capacityPerUser(20)
        .carryingCapacity(100)
        .createDate(Instant.parse("2004-03-27T08:00:00Z"))
        .build();

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void get_all_game_stats() throws Exception {
        Iterable<GameStats> expectedStats = List.of(expectedStats1, expectedStats2);
        when(gameStatsRepository.findAll()).thenReturn(expectedStats);

        MvcResult response = mockMvc.perform(get("/api/gamestats")).andDo(print())
        .andExpect(status().isOk()).andReturn();

        verify(gameStatsRepository, times(1)).findAll();

        String responseString = response.getResponse().getContentAsString();
                List<GameStats> actualStats = objectMapper.readValue(responseString, new TypeReference<List<GameStats>>() {
                });
                assertEquals(expectedStats, actualStats);

    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void get_stats_by_gameId() throws Exception {
        Iterable<GameStats> expectedStats = List.of(expectedStats1);
        when(gameStatsRepository.findAllByGameId(17L)).thenReturn(expectedStats);

        MvcResult response = mockMvc.perform(get("/api/gamestats/game?gameId=17")).andDo(print())
        .andExpect(status().isOk()).andReturn();

        verify(gameStatsRepository, times(1)).findAllByGameId(17L);

        String responseString = response.getResponse().getContentAsString();
                List<GameStats> actualStats = objectMapper.readValue(responseString, new TypeReference<List<GameStats>>() {
                });
                assertEquals(expectedStats, actualStats);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void test_get_csv() throws Exception {
            when(gameStatsRepository.findAllByGameId(17L)).thenReturn(List.of(expectedStats1));
            
            MvcResult response = mockMvc.perform(get("/api/gamestats/download?gameId=17")).andDo(print())
                            .andExpect(status().isOk()).andReturn();

            verify(gameStatsRepository, times(1)).findAllByGameId(eq(17L));
            String responseString = response.getResponse().getContentAsString();

            assertEquals("application/csv", response.getResponse().getContentType());

            String expected =
                    "id,gameId,numCows,avgHealth,effectiveCapacity,numFarmers,capacityPerUser,carryingCapacity,createDate\r\n" +
                    "0,17,20,10.0,100,5,20,100,2004-03-11 00:00:00\r\n";

            assertEquals(expected, responseString);
    }

    @WithMockUser(roles = { "ADMIN" })
    @Test
    public void test_get_all_csv() throws Exception {
            when(gameStatsRepository.findAll()).thenReturn(List.of(expectedStats1, expectedStats2));
            
            MvcResult response = mockMvc.perform(get("/api/gamestats/downloadAll")).andDo(print())
                            .andExpect(status().isOk()).andReturn();

            verify(gameStatsRepository, times(1)).findAll();
            String responseString = response.getResponse().getContentAsString();

            assertEquals("application/csv", response.getResponse().getContentType());

            String expected =
                    "id,gameId,numCows,avgHealth,effectiveCapacity,numFarmers,capacityPerUser,carryingCapacity,createDate\r\n" +
                    "0,17,20,10.0,100,5,20,100,2004-03-11 00:00:00\r\n" +
                    "0,42,120,20.0,200,10,20,100,2004-03-27 00:00:00\r\n";

            assertEquals(expected, responseString);
    }

    @WithMockUser(roles = { "USER", "INSTRUCTOR" })
    @Test
    public void instructor_can_get_the_stats_of_a_game_that_they_manage() throws Exception {
        when(gameStatsRepository.findAllByGameId(17L)).thenReturn(List.of(expectedStats1));

        mockMvc.perform(get("/api/gamestats/game?gameId=17")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].numCows").value(20));
        mockMvc.perform(get("/api/gamestats/download?gameId=17")).andExpect(status().isOk());

        verify(gameAccessService, times(2)).checkCanManageGame(any(), eq(17L));
    }

    @WithMockUser(roles = { "USER", "INSTRUCTOR" })
    @Test
    public void instructor_cannot_get_the_stats_of_another_game() throws Exception {
        doThrow(new GameManagementDeniedException(42L)).when(gameAccessService).checkCanManageGame(any(), eq(42L));

        for (String url : List.of("game?gameId=42", "download?gameId=42")) {
            mockMvc.perform(get("/api/gamestats/" + url)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("You cannot manage the game with id 42"));
        }

        verifyNoInteractions(gameStatsRepository);
    }

    @WithMockUser(roles = { "USER", "INSTRUCTOR" })
    @Test
    public void instructor_cannot_get_the_stats_of_every_game() throws Exception {
        mockMvc.perform(get("/api/gamestats")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/gamestats/downloadAll")).andExpect(status().isForbidden());

        verifyNoInteractions(gameStatsRepository);
    }

    @WithMockUser(roles = { "USER" })
    @Test
    public void player_cannot_get_stats() throws Exception {
        mockMvc.perform(get("/api/gamestats/game?gameId=17")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/gamestats/download?gameId=17")).andExpect(status().isForbidden());

        verifyNoInteractions(gameStatsRepository);
    }
}
