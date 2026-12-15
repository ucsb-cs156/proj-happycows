package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.NotEnrolledInCourseAssociatedWithGameException;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;

@ExtendWith(MockitoExtension.class)
public class FarmerLookupServiceTests {

  @Mock FarmerRepository farmerRepository;
  @Mock GameRepository gameRepository;
  @Mock CourseAccessService courseAccessService;

  @InjectMocks FarmerLookupService farmerLookupService;

  // distinct ids, so that swapped arguments are detectable
  User user = User.builder().id(42L).build();
  Game openGame = Game.builder().id(7L).build();
  Game courseGame = Game.builder().id(7L).courseId(5L).build();
  Farmer farmer = Farmer.builder().user(user).game(openGame).build();

  @Test
  public void a_game_without_a_course_is_open_to_every_user() {
    when(gameRepository.findById(7L)).thenReturn(Optional.of(openGame));

    assertSame(openGame, farmerLookupService.getGameForUser(user, 7L));
    verifyNoInteractions(courseAccessService);
  }

  @Test
  public void a_user_on_the_roster_gets_the_course_linked_game() {
    when(gameRepository.findById(7L)).thenReturn(Optional.of(courseGame));
    when(courseAccessService.isEligibleForGame(user, courseGame)).thenReturn(true);

    assertSame(courseGame, farmerLookupService.getGameForUser(user, 7L));
  }

  @Test
  public void a_user_who_is_not_on_the_roster_is_refused() {
    when(gameRepository.findById(7L)).thenReturn(Optional.of(courseGame));
    when(courseAccessService.isEligibleForGame(user, courseGame)).thenReturn(false);

    assertThrows(
        NotEnrolledInCourseAssociatedWithGameException.class,
        () -> farmerLookupService.getGameForUser(user, 7L));
    assertThrows(
        NotEnrolledInCourseAssociatedWithGameException.class,
        () -> farmerLookupService.getOwnFarmer(user, 7L));
    verifyNoInteractions(farmerRepository);
  }

  @Test
  public void a_game_that_does_not_exist_is_not_found() {
    when(gameRepository.findById(7L)).thenReturn(Optional.empty());

    EntityNotFoundException e =
        assertThrows(
            EntityNotFoundException.class, () -> farmerLookupService.getOwnFarmer(user, 7L));
    assertEquals("Game with id 7 not found", e.getMessage());
  }

  @Test
  public void own_farmer_is_the_farmer_of_that_user_in_that_game() {
    when(gameRepository.findById(7L)).thenReturn(Optional.of(openGame));
    when(farmerRepository.findByGameIdAndUserId(7L, 42L)).thenReturn(Optional.of(farmer));

    assertSame(farmer, farmerLookupService.getOwnFarmer(user, 7L));
  }

  @Test
  public void any_farmer_is_found_without_checking_the_roster() {
    when(farmerRepository.findByGameIdAndUserId(7L, 42L)).thenReturn(Optional.of(farmer));

    assertSame(farmer, farmerLookupService.getAnyFarmer(7L, 42L));
    verifyNoInteractions(gameRepository, courseAccessService);
  }

  @Test
  public void a_farmer_who_does_not_exist_is_not_found() {
    when(farmerRepository.findByGameIdAndUserId(7L, 42L)).thenReturn(Optional.empty());

    EntityNotFoundException e =
        assertThrows(
            EntityNotFoundException.class, () -> farmerLookupService.getAnyFarmer(7L, 42L));
    assertEquals("Farmer with gameId 7 and userId 42 not found", e.getMessage());
  }
}
