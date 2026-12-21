package edu.ucsb.cs156.happiercows.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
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
import java.util.List;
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

  // Paging, sorting and searching (see issue #490)

  private static final String PAGED = "/api/admin/users?page=0&pageSize=20&sortField=email&sortDirection=ASC";
  private static final String SEARCH = "/api/admin/users/q?searchString=gau&page=0&pageSize=20&sortField=email&sortDirection=ASC";

  private static Pageable sortedBy(int page, int pageSize, Sort.Direction direction, String field) {
    return PageRequest.of(page, pageSize, Sort.by(direction, field).and(Sort.by("id")));
  }

  @ParameterizedTest
  @ValueSource(strings = { PAGED, SEARCH })
  public void paging_and_search__logged_out(String url) throws Exception {
    mockMvc.perform(get(url)).andExpect(status().is(403));
    verifyNoInteractions(userRepository);
  }

  @WithMockUser(roles = { "USER", "INSTRUCTOR" })
  @ParameterizedTest
  @ValueSource(strings = { PAGED, SEARCH })
  public void paging_and_search__instructor_and_player_are_refused(String url) throws Exception {
    mockMvc.perform(get(url)).andExpect(status().is(403));
    verifyNoInteractions(userRepository);
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void admin_gets_one_page_of_users_sorted_then_by_id() throws Exception {
    Pageable pageable = sortedBy(1, 2, Sort.Direction.DESC, "email");
    User u3 = User.builder().id(3L).email("c@ucsb.edu").build();
    User u4 = User.builder().id(4L).email("b@ucsb.edu").build();
    when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(u3, u4), pageable, 5));

    mockMvc.perform(get("/api/admin/users?page=1&pageSize=2&sortField=email&sortDirection=DESC"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(3))
        .andExpect(jsonPath("$.content[0].email").value("c@ucsb.edu"))
        .andExpect(jsonPath("$.content[1].id").value(4))
        .andExpect(jsonPath("$.totalElements").value(5))
        .andExpect(jsonPath("$.totalPages").value(3));

    verify(userRepository, never()).findAll();
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void admin_searches_email_and_all_three_names_for_the_same_text() throws Exception {
    Pageable pageable = sortedBy(0, 1, Sort.Direction.ASC, "familyName");
    User u = User.builder().id(7L).email("cgaucho@ucsb.edu").build();
    when(userRepository
        .findByEmailContainingIgnoreCaseOrGivenNameContainingIgnoreCaseOrFamilyNameContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            "GauCHO", "GauCHO", "GauCHO", "GauCHO", pageable))
        .thenReturn(new PageImpl<>(List.of(u), pageable, 1));

    mockMvc.perform(get("/api/admin/users/q?searchString=GauCHO&page=0&pageSize=1&sortField=familyName&sortDirection=ASC"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].email").value("cgaucho@ucsb.edu"))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  @WithMockUser(roles = { "ADMIN" })
  @ParameterizedTest
  @ValueSource(strings = { "id", "email", "givenName", "familyName", "lastOnline", "admin", "instructor", "suspended" })
  public void admin_can_sort_by_each_column_of_the_users_table(String field) throws Exception {
    Pageable pageable = sortedBy(0, 10, Sort.Direction.ASC, field);
    when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

    mockMvc.perform(get("/api/admin/users?page=0&pageSize=10&sortField=" + field + "&sortDirection=ASC"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));

    verify(userRepository).findAll(pageable);
  }

  private void expectRefusal(String query, String message) throws Exception {
    for (String url : List.of("/api/admin/users?", "/api/admin/users/q?searchString=gau&")) {
      MvcResult response = mockMvc.perform(get(url + query))
          .andExpect(status().isBadRequest()).andReturn();
      Map<String, Object> json = responseToJson(response);
      assertEquals("InvalidPageRequestException", json.get("type"), url);
      assertEquals(message, json.get("message"), url);
    }
    verifyNoInteractions(userRepository);
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void an_unknown_sort_field_is_refused_with_the_valid_ones() throws Exception {
    expectRefusal("page=0&pageSize=20&sortField=googleSub&sortDirection=ASC",
        "googleSub is not a valid sort field. Valid values are "
            + "[id, email, givenName, familyName, lastOnline, admin, instructor, suspended]");
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void an_unknown_sort_direction_is_refused_with_the_valid_ones() throws Exception {
    expectRefusal("page=0&pageSize=20&sortField=email&sortDirection=asc",
        "asc is not a valid sort direction. Valid values are [ASC, DESC]");
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void a_page_before_the_first_is_refused() throws Exception {
    expectRefusal("page=-1&pageSize=20&sortField=email&sortDirection=ASC", "page must be 0 or more, not -1");
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void a_page_with_no_room_for_users_is_refused() throws Exception {
    expectRefusal("page=0&pageSize=0&sortField=email&sortDirection=ASC", "pageSize must be 1 or more, not 0");
  }

  // The paging parameters are checked in this order, so the first problem is the one reported.
  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void the_first_problem_is_the_one_reported() throws Exception {
    expectRefusal("page=-1&pageSize=0&sortField=x&sortDirection=x", "page must be 0 or more, not -1");
    expectRefusal("page=0&pageSize=0&sortField=x&sortDirection=x", "pageSize must be 1 or more, not 0");
    expectRefusal("page=0&pageSize=1&sortField=x&sortDirection=x",
        "x is not a valid sort field. Valid values are "
            + "[id, email, givenName, familyName, lastOnline, admin, instructor, suspended]");
  }

  @WithMockUser(roles = { "ADMIN" })
  @Test
  public void without_all_four_paging_parameters_the_whole_list_is_returned_as_before() throws Exception {
    when(userRepository.findAll()).thenReturn(List.of(User.builder().id(1L).build()));

    mockMvc.perform(get("/api/admin/users?page=0&pageSize=20"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1));

    verify(userRepository, never()).findAll(any(Pageable.class));
  }
}
