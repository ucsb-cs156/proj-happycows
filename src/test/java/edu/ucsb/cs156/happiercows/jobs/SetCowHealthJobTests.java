package edu.ucsb.cs156.happiercows.jobs;

import edu.ucsb.cs156.happiercows.JobTestCase;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.jobs.entities.Job;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.HerdRepository;
import edu.ucsb.cs156.happiercows.entities.Herd;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.same;

@ExtendWith(SpringExtension.class)
@ContextConfiguration
public class SetCowHealthJobTests extends JobTestCase {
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
    HerdRepository herdRepository;

    private User user = User
            .builder()
            .id(1L)
            .fullName("Chris Gaucho")
            .email("cgaucho@example.org")
            .build();

    private Game testGame = Game
            .builder()
            .id(117L)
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

        when(gameRepository.findById(any())).thenReturn(Optional.empty());

        // Act
        SetCowHealthJob setCowHealthJob = new SetCowHealthJob(117L, 2.0, gameRepository, farmerRepository,
                userRepository, herdRepository, farmLock);
        setCowHealthJob.accept(ctx);

        // Assert
        String expected = """
                Setting cow health...
                No game found for id 117""";

        assertEquals(expected, jobStarted.getLog());

    }


    @Test
    void test_skips_game_when_game_not_in_progress() throws Exception {

        // Arrange
        Job jobStarted = Job.builder().build();
        JobContext ctx = new JobContext(null, jobStarted);

        Game futureGame = Game
                .builder()
                .id(117L)
                .name("future game")
                .cowPrice(10)
                .milkPrice(2)
                .startingBalance(300)
                .startingDate(LocalDateTime.now().plusDays(5))
                .lastDate(LocalDateTime.now().plusDays(10))
                .carryingCapacity(100)
                .degradationRate(0.01)
                .build();

        when(gameRepository.findById(117L)).thenReturn(Optional.of(futureGame));

        // Act
        SetCowHealthJob setCowHealthJob = new SetCowHealthJob(117L, 2.0, gameRepository, farmerRepository,
                userRepository, herdRepository, farmLock);
        setCowHealthJob.accept(ctx);

        // Assert
        String expected = """
                Setting cow health...
                Skipping Game id=117 (future game) because the game is not in progress""";

        assertEquals(expected, jobStarted.getLog());
    }

    Farmer getFarmer() {
        return Farmer
                .builder()
                .user(user)
                .game(testGame)
                .totalWealth(300)
                .numOfCows(5)
                .cowHealth(50)
                .build();
    }

    @Test
    void test_updating_to_new_values_for_multiple() throws Exception {

        // Arrange
        Job jobStarted = Job.builder().build();
        JobContext ctx = new JobContext(null, jobStarted);

        var farmerList = Arrays.asList(
                getFarmer(),
                getFarmer(),
                getFarmer()
        );

        when(gameRepository.findById(117L)).thenReturn(Optional.of(testGame));
        when(farmerRepository.findByGameId(testGame.getId()))
                .thenReturn(farmerList);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        // The three farmers share one user id, so give each lookup its own herd.
        when(herdRepository.findByGameIdAndUserId(117L, 1L)).thenAnswer(
                invocation -> List.of(Herd.builder().herdNumber(1).numCows(5).health(50).build()));

        // Act
        SetCowHealthJob setCowHealthJob = new SetCowHealthJob(117, 2, gameRepository, farmerRepository,
                userRepository, herdRepository, farmLock);
        setCowHealthJob.accept(ctx);

        // Assert

        String expected = """
                Setting cow health...
                Game test game
                User: Chris Gaucho, numCows: 5, cowHealth: 50.0
                 Herd #1: old health: 50.0, new health: 2.0
                 old cow health: 50.0, new cow health: 2.0
                User: Chris Gaucho, numCows: 5, cowHealth: 50.0
                 Herd #1: old health: 50.0, new health: 2.0
                 old cow health: 50.0, new cow health: 2.0
                User: Chris Gaucho, numCows: 5, cowHealth: 50.0
                 Herd #1: old health: 50.0, new health: 2.0
                 old cow health: 50.0, new cow health: 2.0
                Cow health has been set!""";

        assertEquals(expected, jobStarted.getLog());
        farmerList.forEach(farmer -> assertEquals(2.0, farmer.getCowHealth()));
    }

    @Test
    void sets_the_health_of_every_herd_too() throws Exception {
        Job jobStarted = Job.builder().build();
        JobContext ctx = new JobContext(null, jobStarted);

        Farmer farmer = getFarmer();
        Herd herd1 = Herd.builder().id(1L).farmer(farmer).herdNumber(1).numCows(2).health(80).build();
        Herd herd2 = Herd.builder().id(2L).farmer(farmer).herdNumber(2).numCows(3).health(40).build();

        when(gameRepository.findById(117L)).thenReturn(Optional.of(testGame));
        when(farmerRepository.findByGameId(117L)).thenReturn(List.of(farmer));
        when(herdRepository.findByGameIdAndUserId(117L, 1L)).thenReturn(List.of(herd1, herd2));

        new SetCowHealthJob(117L, 2.0, gameRepository, farmerRepository, userRepository, herdRepository, farmLock)
                .accept(ctx);

        assertEquals(2.0, herd1.getHealth());
        assertEquals(2.0, herd2.getHealth());
        verify(herdRepository).save(herd1);
        verify(herdRepository).save(herd2);
        assertEquals(2.0, farmer.getCowHealth());
        verify(farmerRepository).save(farmer);

        String expected = """
                Setting cow health...
                Game test game
                User: Chris Gaucho, numCows: 5, cowHealth: 50.0
                 Herd #1: old health: 80.0, new health: 2.0
                 Herd #2: old health: 40.0, new health: 2.0
                 old cow health: 50.0, new cow health: 2.0
                Cow health has been set!""";
        assertEquals(expected, jobStarted.getLog());
    }

    @Test
    void farmer_with_no_herds_is_set_to_100_not_the_new_health() throws Exception {
        Job jobStarted = Job.builder().build();
        JobContext ctx = new JobContext(null, jobStarted);

        // 42 is not a value a farmer with no cows should have; it shows that
        // the job sets 100 and does not just leave the old value alone.
        Farmer farmer = Farmer
                .builder()
                .user(user)
                .game(testGame)
                .totalWealth(300)
                .numOfCows(0)
                .cowHealth(42)
                .build();

        when(gameRepository.findById(117L)).thenReturn(Optional.of(testGame));
        when(farmerRepository.findByGameId(117L)).thenReturn(List.of(farmer));
        when(herdRepository.findByGameIdAndUserId(117L, 1L)).thenReturn(List.of());

        new SetCowHealthJob(117L, 2.0, gameRepository, farmerRepository, userRepository, herdRepository, farmLock)
                .accept(ctx);

        assertEquals(100.0, farmer.getCowHealth());
        verify(farmerRepository).save(farmer);
        verify(herdRepository, never()).save(any());

        String expected = """
                Setting cow health...
                Game test game
                User: Chris Gaucho, numCows: 0, cowHealth: 42.0
                 old cow health: 42.0, new cow health: 100.0
                Cow health has been set!""";
        assertEquals(expected, jobStarted.getLog());
    }

    @Test
    void does_not_touch_herds_when_no_game_found() throws Exception {
        JobContext ctx = new JobContext(null, Job.builder().build());
        when(gameRepository.findById(any())).thenReturn(Optional.empty());

        new SetCowHealthJob(117L, 2.0, gameRepository, farmerRepository, userRepository, herdRepository, farmLock)
                .accept(ctx);

        verify(herdRepository, never()).save(any());
    }


    @Test
    void changes_the_farmer_as_now_stored_not_the_copy_it_listed() throws Exception {
        JobContext ctx = new JobContext(null, Job.builder().build());

        // The farmer has spent money since the job listed the farmers.
        Farmer listed = getFarmer();
        Farmer stored = getFarmer();
        stored.setTotalWealth(20);
        Herd herd = Herd.builder().id(1L).farmer(stored).herdNumber(1).numCows(5).health(50).build();
        FarmLock storedFarmerLock = (farmer, change) -> {
            assertSame(listed, farmer);
            change.accept(stored);
        };

        when(gameRepository.findById(117L)).thenReturn(Optional.of(testGame));
        when(farmerRepository.findByGameId(117L)).thenReturn(List.of(listed));
        when(herdRepository.findByGameIdAndUserId(117L, 1L)).thenReturn(List.of(herd));

        new SetCowHealthJob(117L, 2.0, gameRepository, farmerRepository, userRepository, herdRepository,
                storedFarmerLock).accept(ctx);

        assertEquals(2.0, stored.getCowHealth());
        assertEquals(20.0, stored.getTotalWealth());
        verify(farmerRepository).save(same(stored));
        assertEquals(50.0, listed.getCowHealth());
        verify(farmerRepository, never()).save(same(listed));
    }

    @Test
    void the_scope_of_the_job_is_its_game() {
        SingleGameJob job = new SetCowHealthJob(17L, 2.0, gameRepository, farmerRepository, userRepository,
                herdRepository, farmLock);

        assertEquals("game", job.getScopeType());
        assertEquals(17L, job.getScopeId());
    }
}
