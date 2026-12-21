package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;

// Admins can page through, sort and search the list of users (see issue #490).
// This runs the endpoints against a real database, with players in games, so
// that each user also brings their list of games.
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Import(TestConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class UsersSearchIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository userRepository;
    @Autowired GameRepository gameRepository;
    @Autowired FarmerRepository farmerRepository;

    @BeforeEach
    void setUp() {
        Game first = game("First game");
        Game second = game("Second game");
        player("ann@ucsb.edu", "Ann", "Gaucho", first, second);
        player("bea@ucsb.edu", "Bea", "Storke", first);
        player("cgaucho@ucsb.edu", "Cal", "Lee", second);
        player("dee@ucsb.edu", "GAUCHITA", "Dunn");
        userRepository.save(User.builder().email("admin@ucsb.edu").givenName("Ada").familyName("Admin")
                .fullName("Ada Admin").admin(true).build());
        userRepository.save(User.builder().email("eli@ucsb.edu").givenName("Eli").familyName("Instructor")
                .fullName("Eli Instructor").instructor(true).build());
    }

    private Game game(String name) {
        return gameRepository.save(Game.builder().name(name)
                .startingDate(LocalDateTime.now().minusDays(1)).lastDate(LocalDateTime.now().plusDays(1)).build());
    }

    private void player(String email, String givenName, String familyName, Game... games) {
        User user = userRepository.save(User.builder().email(email).givenName(givenName).familyName(familyName)
                .fullName(givenName + " " + familyName).build());
        for (Game game : games) {
            farmerRepository.save(Farmer.builder().user(user).game(game).username(user.getFullName())
                    .totalWealth(100).numOfCows(1).cowHealth(100).build());
        }
    }

    // The app sets ROLE_ADMIN and ROLE_INSTRUCTOR from the user's row in the database.
    private MockHttpServletResponse as(String email, String url) throws Exception {
        return mockMvc.perform(get(url).with(oauth2Login()
                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                }))).andReturn().getResponse();
    }

    private Map<String, Object> page(String url) throws Exception {
        MockHttpServletResponse response = as("admin@ucsb.edu", url);
        assertEquals(200, response.getStatus(), response.getContentAsString());
        return mapper.readValue(response.getContentAsString(), new TypeReference<Map<String, Object>>() {});
    }

    @SuppressWarnings("unchecked")
    private static List<String> emails(Map<String, Object> page) {
        List<String> emails = new ArrayList<>();
        for (Map<String, Object> user : (List<Map<String, Object>>) page.get("content")) {
            emails.add((String) user.get("email"));
        }
        return emails;
    }

    @Test
    public void an_admin_finds_users_by_part_of_their_email_or_name_one_page_at_a_time() throws Exception {
        String search = "/api/admin/users/q?searchString=gAuCh&pageSize=2&sortField=email&sortDirection=ASC&page=";

        Map<String, Object> first = page(search + 0);
        Map<String, Object> second = page(search + 1);

        assertEquals(List.of("ann@ucsb.edu", "cgaucho@ucsb.edu"), emails(first));
        assertEquals(List.of("dee@ucsb.edu"), emails(second));
        assertEquals(3, first.get("totalElements"));
        assertEquals(2, first.get("totalPages"));
    }

    // Everyone but the admin is not an admin, so the id decides their order.
    @Test
    public void an_admin_pages_through_everyone_with_each_user_on_exactly_one_page() throws Exception {
        String paged = "/api/admin/users?pageSize=2&sortField=admin&sortDirection=DESC&page=";

        List<String> all = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            all.addAll(emails(page(paged + page)));
        }

        assertEquals(List.of("admin@ucsb.edu", "ann@ucsb.edu", "bea@ucsb.edu", "cgaucho@ucsb.edu", "dee@ucsb.edu",
                "eli@ucsb.edu"), all);
    }

    @Test
    public void the_paged_list_has_what_the_users_table_shows() throws Exception {
        Map<String, Object> page = page("/api/admin/users/q?searchString=ann@&page=0&pageSize=20"
                + "&sortField=id&sortDirection=ASC");

        @SuppressWarnings("unchecked")
        Map<String, Object> ann = ((List<Map<String, Object>>) page.get("content")).get(0);
        assertEquals("Ann Gaucho", ann.get("fullName"));
        assertEquals(false, ann.get("admin"));
        assertEquals(false, ann.get("instructor"));
        assertEquals(false, ann.get("suspended"));
        assertEquals(2, ((List<?>) ann.get("game")).size());
    }

    @Test
    public void instructors_and_players_cannot_list_or_search_users() throws Exception {
        for (String email : List.of("bea@ucsb.edu", "eli@ucsb.edu")) {
            assertEquals(403, as(email, "/api/admin/users?page=0&pageSize=20&sortField=id&sortDirection=ASC")
                    .getStatus(), email);
            assertEquals(403, as(email, "/api/admin/users/q?searchString=a&page=0&pageSize=20&sortField=id"
                    + "&sortDirection=ASC").getStatus(), email);
        }
    }
}
