package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;

// That the lock really makes two changes take turns is tested against a real
// database, in FarmerConcurrencyIT and JobConcurrencyIT.
@ExtendWith(SpringExtension.class)
@ContextConfiguration
public class FarmLockServiceTests {

    @Mock
    FarmerRepository farmerRepository;

    @InjectMocks
    FarmLockService farmLockService;

    private final User user = User.builder().id(1L).fullName("Chris Gaucho").build();
    private final Game game = Game.builder().id(2L).name("test game").build();

    private Farmer farmerWithWealth(double totalWealth) {
        return Farmer.builder().user(user).game(game).totalWealth(totalWealth).build();
    }

    @Test
    void runs_the_change_on_the_farmer_as_now_stored_and_locked() {
        Farmer listed = farmerWithWealth(100);
        Farmer stored = farmerWithWealth(70);
        when(farmerRepository.findByGameIdAndUserIdForUpdate(2L, 1L)).thenReturn(Optional.of(stored));
        List<Farmer> changed = new ArrayList<>();

        farmLockService.withLockedFarmer(listed, changed::add);

        assertEquals(1, changed.size());
        assertSame(stored, changed.get(0));
    }

    @Test
    void does_not_run_the_change_for_a_farmer_who_no_longer_exists() {
        Farmer listed = farmerWithWealth(100);
        when(farmerRepository.findByGameIdAndUserIdForUpdate(2L, 1L)).thenReturn(Optional.empty());
        List<Farmer> changed = new ArrayList<>();

        farmLockService.withLockedFarmer(listed, changed::add);

        assertEquals(List.of(), changed);
    }
}
