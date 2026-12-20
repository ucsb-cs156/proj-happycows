package edu.ucsb.cs156.happiercows.jobs;

import edu.ucsb.cs156.happiercows.JobTestCase;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.jobs.entities.Job;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.FarmLock;
import edu.ucsb.cs156.jobs.services.JobContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(SpringExtension.class)
@ContextConfiguration
public class MilkTheCowsJobIndTests extends JobTestCase {
    // Stands in for the per-farm lock: runs the change on the farmer it is
    // given, with no transaction.
    private final FarmLock farmLock = (farmer, change) -> change.accept(farmer);

    @Mock
    GameRepository gameRepository;

    @Mock
    FarmerRepository farmerRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    ProfitRepository profitRepository;

    private User user = User
            .builder()
            .id(1L)
            .fullName("Chris Gaucho")
            .email("cgaucho@example.org")
            .build();

    private Game testGame = Game
            .builder()
            .name("test game")
            .cowPrice(10)
            .milkPrice(2)
            .startingBalance(300)
            .startingDate(LocalDateTime.now().minusDays(5))
            .lastDate(LocalDateTime.now().plusDays(5))
            .carryingCapacity(100)
            .degradationRate(0.01)
            .build();

    @Test
    void error_msg_when_no_game_found() throws Exception {

        // Arrange
        Job jobStarted = Job.builder().build();
        JobContext ctx = new JobContext(null, jobStarted);

        when(gameRepository.findById(1L)).thenReturn(Optional.empty());

        // Act
        MilkTheCowsJobInd MilkTheCowsJobInd = new MilkTheCowsJobInd(gameRepository, farmerRepository,
                userRepository, profitRepository, farmLock, 1L);
        MilkTheCowsJobInd.accept(ctx);

        // Assert
        String expected = """
                Starting to milk the cows
                No game found for id 1""";
        assertEquals(expected, jobStarted.getLog());
    }

    @Test
    void test_log_output_with_game_and_farmer() throws Exception {

        // Arrange
        Job jobStarted = Job.builder().build();
        JobContext ctx = new JobContext(null, jobStarted);

        Farmer origFarmer = Farmer
                .builder()
                .user(user)
                .game(testGame)
                .totalWealth(300)
                .numOfCows(1)
                .cowHealth(10)
                .build();

        when(gameRepository.findAll()).thenReturn(Arrays.asList(testGame));
        when(farmerRepository.findByGameId(testGame.getId()))
                .thenReturn(Arrays.asList(origFarmer));
        when(gameRepository.getNumCows(testGame.getId())).thenReturn(Optional.of(Integer.valueOf(1)));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(gameRepository.findById(eq(1L))).thenReturn(Optional.of(testGame));

        // Act
        MilkTheCowsJobInd milkTheCowsJobInd = new MilkTheCowsJobInd(gameRepository, farmerRepository,
                userRepository, profitRepository, farmLock, 1L);
        milkTheCowsJobInd.accept(ctx);
        

        // Assert

        String expected = """
                Starting to milk the cows
                Milking cows for Game: test game, Milk Price: $2.00
                User: Chris Gaucho, numCows: 1, cowHealth: 10.0, totalWealth: $300.00
                Profit for user: Chris Gaucho is: $0.20, newWealth: $300.20
                Cows have been milked!""";

        assertEquals(expected, jobStarted.getLog());
    }

    @Test
    void test_skips_game_when_game_not_in_progress() throws Exception {

        // Arrange
        Job jobStarted = Job.builder().build();
        JobContext ctx = new JobContext(null, jobStarted);

        Game futureGame = Game
                .builder()
                .name("future game")
                .cowPrice(10)
                .milkPrice(2)
                .startingBalance(300)
                .startingDate(LocalDateTime.now().plusDays(5))
                .lastDate(LocalDateTime.now().plusDays(10))
                .carryingCapacity(100)
                .degradationRate(0.01)
                .build();

        when(gameRepository.findById(eq(1L))).thenReturn(Optional.of(futureGame));

        // Act
        MilkTheCowsJobInd milkTheCowsJobInd = new MilkTheCowsJobInd(gameRepository, farmerRepository,
                userRepository, profitRepository, farmLock, 1L);
        milkTheCowsJobInd.accept(ctx);

        // Assert
        String expected = """
                Starting to milk the cows
                Skipping Game id=0 (future game) because the game is not in progress""";

        assertEquals(expected, jobStarted.getLog());
    }

    @Test
    void game_id_getter_returns_value_from_constructor() {

        MilkTheCowsJobInd job = new MilkTheCowsJobInd(gameRepository, farmerRepository,
                userRepository, profitRepository, farmLock, 42L);

        assertEquals(42L, job.getGameID());
    }


    @Test
    void milks_the_farmer_as_now_stored_not_the_copy_it_listed() throws Exception {
        JobContext ctx = new JobContext(null, Job.builder().build());

        // The farmer has bought 4 cows for $40 since the job listed the farmers.
        Farmer listed = Farmer.builder().user(user).game(testGame).totalWealth(300).numOfCows(1).cowHealth(100)
                .build();
        Farmer stored = Farmer.builder().user(user).game(testGame).totalWealth(260).numOfCows(5).cowHealth(100)
                .build();
        FarmLock storedFarmerLock = (farmer, change) -> {
            assertSame(listed, farmer);
            change.accept(stored);
        };

        when(gameRepository.findById(eq(1L))).thenReturn(Optional.of(testGame));
        when(farmerRepository.findByGameId(testGame.getId())).thenReturn(Arrays.asList(listed));

        new MilkTheCowsJobInd(gameRepository, farmerRepository, userRepository, profitRepository, storedFarmerLock,
                1L).accept(ctx);

        // 5 cows at 100 health, with milk at $2
        assertEquals(270.0, stored.getTotalWealth());
        verify(farmerRepository).save(same(stored));
        assertEquals(300.0, listed.getTotalWealth());
        verify(farmerRepository, never()).save(same(listed));
    }

    @Test
    void the_scope_of_the_job_is_its_game() {
        SingleGameJob job = new MilkTheCowsJobInd(gameRepository, farmerRepository, userRepository, profitRepository,
                farmLock, 17L);

        assertEquals("game", job.getScopeType());
        assertEquals(17L, job.getScopeId());
    }
}
