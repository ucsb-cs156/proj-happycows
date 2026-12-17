package edu.ucsb.cs156.happiercows.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;

import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

@WebMvcTest(controllers = UsersController.class)
@Import(TestConfig.class)
public class UsersControllerTests extends ControllerTestCase {

  @MockBean
  UserRepository userRepository;

  @Test
  public void users__logged_out() throws Exception {
    mockMvc.perform(get("/api/admin/users"))
        .andExpect(status().is(403));
  }

  @WithMockUser(roles = { "USER" })
  @Test
  public void users__user_logged_in() throws Exception {
    mockMvc.perform(get("/api/admin/users"))
        .andExpect(status().is(403));
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void users__admin_logged_in() throws Exception {

    
    // arrange

    User u1 = User.builder().id(1L).build();
    User u2 = User.builder().id(2L).build();
    User u = currentUserService.getCurrentUser().getUser();

    ArrayList<User> expectedUsers = new ArrayList<>();
    expectedUsers.addAll(Arrays.asList(u1, u2, u));

    when(userRepository.findAll()).thenReturn(expectedUsers);
    String expectedJson = mapper.writeValueAsString(expectedUsers);

    // act

    MvcResult response = mockMvc.perform(get("/api/admin/users"))
        .andExpect(status().isOk()).andReturn();

    // assert

    verify(userRepository, times(1)).findAll();
    String responseString = response.getResponse().getContentAsString();
    assertEquals(expectedJson, responseString);

  }


  @WithMockUser(roles = {"USER"})
  @Test
  public void regular_user_cannot_suspend_user() throws Exception { 
    mockMvc.perform(post("/api/admin/users/suspend")
                .param("userId", "1")
                .with(csrf()))
                .andExpect(status().isForbidden());
  }

  @WithMockUser(roles = {"USER"})
  @Test
  public void regular_user_cannot_restore_user() throws Exception {
    mockMvc.perform(post("/api/admin/users/restore")
                .param("userId", "1")
                .with(csrf()))
                .andExpect(status().isForbidden());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_user_can_suspend_user() throws Exception {
    User u1 = User.builder().id(1L).build();
    User user = spy(u1);
    when(userRepository.findById(u1.getId())).thenReturn(Optional.of(user));
    when(userRepository.save(any(User.class))).thenReturn(user);

    MvcResult response = mockMvc.perform(post("/api/admin/users/suspend").param("userId", "1").with(csrf())).andExpect(status().isOk()).andReturn();

    verify(userRepository, times(1)).save(user);
    verify(user, times(1)).setSuspended(true);

    Map<String, Object> json = responseToJson(response);
    assertEquals("User with id 1 suspended", json.get("message"));
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_user_can_restore_user() throws Exception {
    User u1 = User.builder().id(1L).build();
    User user = spy(u1);
    when(userRepository.findById(u1.getId())).thenReturn(Optional.of(user));
    when(userRepository.save(any(User.class))).thenReturn(user);

    MvcResult response = mockMvc.perform(post("/api/admin/users/restore").param("userId", "1").with(csrf())).andExpect(status().isOk()).andReturn();

    verify(userRepository, times(1)).save(user);
    verify(user, times(1)).setSuspended(false);
    Map<String, Object> json = responseToJson(response);
    assertEquals("User with id 1 restored", json.get("message"));
  }

  @WithMockUser(roles={"ADMIN"})
  @Test
  public void admin_user_cannot_suspend_invalid_user() throws Exception {
    when(userRepository.findById(1L)).thenReturn(Optional.empty());

    mockMvc.perform(post("/api/admin/users/suspend").param("userId", "1").with(csrf())).andExpect(status().isNotFound());
  }

  @WithMockUser(roles={"ADMIN"})
  @Test
  public void admin_user_cannot_restore_invalid_user() throws Exception {
    when(userRepository.findById(1L)).thenReturn(Optional.empty());

    mockMvc.perform(post("/api/admin/users/restore").param("userId", "1").with(csrf())).andExpect(status().isNotFound());
  }

  @WithMockUser(roles = {"USER", "INSTRUCTOR"})
  @Test
  public void only_admins_can_make_or_remove_an_instructor() throws Exception {
    for (String action : Arrays.asList("makeInstructor", "removeInstructor")) {
      mockMvc.perform(post("/api/admin/users/" + action).param("userId", "1").with(csrf()))
          .andExpect(status().isForbidden());
    }
    verify(userRepository, times(0)).save(any(User.class));
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_make_a_user_an_instructor() throws Exception {
    User user = User.builder().id(1L).build();
    assertFalse(user.isInstructor(), "users are not instructors unless an admin makes them one");
    when(userRepository.findById(1L)).thenReturn(Optional.of(user));

    MvcResult response = mockMvc.perform(post("/api/admin/users/makeInstructor").param("userId", "1").with(csrf()))
        .andExpect(status().isOk()).andReturn();

    verify(userRepository, times(1)).save(user);
    assertTrue(user.isInstructor());
    assertFalse(user.isAdmin(), "making a user an instructor must not make them an admin");
    assertEquals("User with id 1 is now an instructor", responseToJson(response).get("message"));
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_remove_the_instructor_role() throws Exception {
    User user = User.builder().id(1L).instructor(true).admin(true).build();
    when(userRepository.findById(1L)).thenReturn(Optional.of(user));

    MvcResult response = mockMvc.perform(post("/api/admin/users/removeInstructor").param("userId", "1").with(csrf()))
        .andExpect(status().isOk()).andReturn();

    verify(userRepository, times(1)).save(user);
    assertFalse(user.isInstructor());
    assertTrue(user.isAdmin(), "removing the instructor role must not change whether the user is an admin");
    assertEquals("User with id 1 is no longer an instructor", responseToJson(response).get("message"));
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void making_or_removing_an_instructor_who_does_not_exist_is_not_found() throws Exception {
    when(userRepository.findById(1L)).thenReturn(Optional.empty());

    for (String action : Arrays.asList("makeInstructor", "removeInstructor")) {
      mockMvc.perform(post("/api/admin/users/" + action).param("userId", "1").with(csrf()))
          .andExpect(status().isNotFound());
    }
  }

  @WithMockUser(roles = {"USER"})
  @Test
  public void regular_user_cannot_set_chat_cooldown() throws Exception {
    mockMvc.perform(post("/api/admin/users/chatCooldown").param("userId", "1").param("seconds", "60").with(csrf()))
        .andExpect(status().isForbidden());
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_set_chat_cooldown() throws Exception {
    User user = User.builder().id(1L).build();
    when(userRepository.findById(1L)).thenReturn(Optional.of(user));

    Instant before = Instant.now();
    MvcResult response = mockMvc.perform(post("/api/admin/users/chatCooldown").param("userId", "1").param("seconds", "60").with(csrf()))
        .andExpect(status().isOk()).andReturn();
    Instant after = Instant.now();

    verify(userRepository, times(1)).save(user);
    Instant until = user.getChatCooldownUntil();
    assertEquals(true, !until.isBefore(before.plusSeconds(60)) && !until.isAfter(after.plusSeconds(60)));
    assertEquals("User with id 1 on chat cooldown for 60 seconds", responseToJson(response).get("message"));
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_can_clear_chat_cooldown_with_zero_seconds() throws Exception {
    User user = User.builder().id(1L).chatCooldownUntil(Instant.now().plusSeconds(600)).build();
    when(userRepository.findById(1L)).thenReturn(Optional.of(user));

    MvcResult response = mockMvc.perform(post("/api/admin/users/chatCooldown").param("userId", "1").param("seconds", "0").with(csrf()))
        .andExpect(status().isOk()).andReturn();

    verify(userRepository, times(1)).save(user);
    assertEquals(false, user.getChatCooldownUntil().isAfter(Instant.now()));
    assertEquals("User with id 1 on chat cooldown for 0 seconds", responseToJson(response).get("message"));
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_chat_cooldown_rejects_negative_seconds() throws Exception {
    MvcResult response = mockMvc.perform(post("/api/admin/users/chatCooldown").param("userId", "1").param("seconds", "-1").with(csrf()))
        .andExpect(status().isBadRequest()).andReturn();

    verify(userRepository, times(0)).save(any(User.class));
    assertEquals("seconds must be >= 0", responseToJson(response).get("message"));
  }

  @WithMockUser(roles = {"ADMIN"})
  @Test
  public void admin_chat_cooldown_nonexistent_user() throws Exception {
    when(userRepository.findById(1L)).thenReturn(Optional.empty());

    mockMvc.perform(post("/api/admin/users/chatCooldown").param("userId", "1").param("seconds", "60").with(csrf()))
        .andExpect(status().isNotFound());
  }
}
