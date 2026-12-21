package edu.ucsb.cs156.happiercows.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.errors.EntityNotFoundException;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;
import edu.ucsb.cs156.happiercows.models.CurrentUser;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@ExtendWith(MockitoExtension.class)
class GameAccessServiceTests {
    @Mock
    GameRepository gameRepository;

    @InjectMocks
    GameAccessService service;

    private CurrentUser currentUser(long id, String... roles) {
        return CurrentUser.builder().user(User.builder().id(id).build())
                .roles(Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList()).build();
    }

    @Test
    void management_requires_admin_or_current_instructor_ownership() {
        Game mine = Game.builder().ownerId(7L).build();
        Game theirs = Game.builder().ownerId(8L).build();
        Game unowned = Game.builder().build();
        CurrentUser admin = currentUser(7L, "ROLE_ADMIN");
        CurrentUser instructor = currentUser(7L, "ROLE_INSTRUCTOR");

        assertTrue(service.canManageGame(admin, mine));
        assertTrue(service.canManageGame(admin, theirs));
        assertTrue(service.canManageGame(admin, unowned));
        assertTrue(service.canManageGame(instructor, mine));
        assertFalse(service.canManageGame(instructor, theirs));
        assertFalse(service.canManageGame(instructor, unowned));
        assertFalse(service.canManageGame(currentUser(0L, "ROLE_INSTRUCTOR"), unowned));
        assertFalse(service.canManageGame(currentUser(7L, "ROLE_USER"), mine));
        assertFalse(service.canManageGame(currentUser(7L, "INSTRUCTOR"), mine));
    }

    @Test
    void findGameToManage_returns_authorized_game_and_reports_denial_or_missing() {
        Game mine = Game.builder().id(1L).ownerId(7L).build();
        Game theirs = Game.builder().id(2L).ownerId(8L).build();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(mine));
        when(gameRepository.findById(2L)).thenReturn(Optional.of(theirs));
        when(gameRepository.findById(3L)).thenReturn(Optional.empty());
        CurrentUser instructor = currentUser(7L, "ROLE_INSTRUCTOR");

        assertSame(mine, service.findGameToManage(instructor, 1L));
        assertSame(theirs, service.findGameToManage(currentUser(7L, "ROLE_ADMIN"), 2L));
        assertEquals("You cannot manage the game with id 2",
                assertThrows(GameManagementDeniedException.class,
                        () -> service.findGameToManage(instructor, 2L)).getMessage());
        assertEquals("Game with id 3 not found",
                assertThrows(EntityNotFoundException.class,
                        () -> service.findGameToManage(instructor, 3L)).getMessage());
    }

    @Test
    void admin_check_needs_no_repository_lookup_even_for_null_or_missing_game() {
        CurrentUser admin = currentUser(7L, "ROLE_ADMIN");
        service.checkCanManageGame(admin, null);
        service.checkCanManageGame(admin, 99L);
        verifyNoInteractions(gameRepository);
    }

    @Test
    void non_admin_check_rejects_null_without_lookup() {
        assertThrows(GameManagementDeniedException.class,
                () -> service.checkCanManageGame(currentUser(7L, "ROLE_INSTRUCTOR"), null));
        verify(gameRepository, never()).findById(any());
    }

    @Test
    void non_admin_check_enforces_ownership_and_existence() {
        CurrentUser instructor = currentUser(7L, "ROLE_INSTRUCTOR");
        when(gameRepository.findById(1L)).thenReturn(Optional.of(Game.builder().ownerId(7L).build()));
        when(gameRepository.findById(2L)).thenReturn(Optional.of(Game.builder().ownerId(8L).build()));
        when(gameRepository.findById(3L)).thenReturn(Optional.empty());

        service.checkCanManageGame(instructor, 1L);
        assertThrows(GameManagementDeniedException.class, () -> service.checkCanManageGame(instructor, 2L));
        assertThrows(EntityNotFoundException.class, () -> service.checkCanManageGame(instructor, 3L));
    }

    @Test
    void managed_games_include_all_for_admin_and_only_owned_games_for_instructor() {
        Game mine = Game.builder().id(1L).ownerId(7L).build();
        Game theirs = Game.builder().id(2L).ownerId(8L).build();
        Game unowned = Game.builder().id(3L).build();
        List<Game> games = List.of(mine, theirs, unowned);
        when(gameRepository.findAll()).thenReturn(games);

        assertEquals(games, service.getGamesUserCanManage(currentUser(7L, "ROLE_ADMIN")));
        assertEquals(List.of(mine), service.getGamesUserCanManage(currentUser(7L, "ROLE_INSTRUCTOR")));
        assertEquals(List.of(), service.getGamesUserCanManage(currentUser(7L, "ROLE_USER")));
    }

    @Test
    void owned_games_are_the_same_for_an_admin_as_for_an_instructor() {
        Game mine = Game.builder().id(1L).ownerId(7L).build();
        Game theirs = Game.builder().id(2L).ownerId(8L).build();
        Game unowned = Game.builder().id(3L).build();
        when(gameRepository.findAll()).thenReturn(List.of(mine, theirs, unowned));

        assertEquals(List.of(mine), service.getGamesUserOwns(currentUser(7L, "ROLE_ADMIN")));
        assertEquals(List.of(mine), service.getGamesUserOwns(currentUser(7L, "ROLE_INSTRUCTOR")));
        assertEquals(List.of(), service.getGamesUserOwns(currentUser(9L, "ROLE_ADMIN")));
    }
}
