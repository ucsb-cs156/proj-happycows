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
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;

// The profits table on the play page shows one page of a player's profits at
// a time, and the first page must hold the latest ones (see issue #533). This
// runs the paged endpoints against a real database, with the profits saved out
// of date order, so that a list that comes back in the order it was saved
// does not pass.
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Import(TestConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class ProfitsPagingIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository userRepository;
    @Autowired GameRepository gameRepository;
    @Autowired FarmerRepository farmerRepository;
    @Autowired ProfitRepository profitRepository;

    private Game game;
    private User player;

    @BeforeEach
    void setUp() {
        game = gameRepository.save(Game.builder().name("Profits game")
                .startingDate(LocalDateTime.now().minusDays(10)).lastDate(LocalDateTime.now().plusDays(10)).build());
        player = userRepository.save(User.builder().email("me@example.org").fullName("This Player").build());
        User other = userRepository.save(User.builder().email("other@example.org").fullName("Other Player").build());
        userRepository.save(User.builder().email("admin@example.org").fullName("Admin").admin(true).build());

        Farmer mine = farmer(player);
        Farmer theirs = farmer(other);

        // The number of cows tells the profits apart: 1 is the oldest and 6
        // the newest. Profits 5 and 6 have the same timestamp, and 6 was saved
        // later, so it has the larger id.
        profit(mine, "2026-01-03T12:00:00", 3);
        profit(mine, "2026-01-01T12:00:00", 1);
        profit(mine, "2026-01-05T12:00:00", 5);
        profit(mine, "2026-01-02T12:00:00", 2);
        profit(mine, "2026-01-05T12:00:00", 6);
        profit(mine, "2026-01-04T12:00:00", 4);
        profit(theirs, "2026-01-06T12:00:00", 99);
    }

    private Farmer farmer(User user) {
        return farmerRepository.save(Farmer.builder().user(user).game(game).username(user.getFullName())
                .totalWealth(100).numOfCows(1).cowHealth(100).build());
    }

    private void profit(Farmer farmer, String timestamp, int numCows) {
        profitRepository.save(Profit.builder().farmer(farmer).amount(10.0 * numCows)
                .timestamp(LocalDateTime.parse(timestamp)).numCows(numCows).avgCowHealth(100).build());
    }

    // The app sets ROLE_ADMIN from the user's row in the database.
    private MockHttpServletResponse as(String email, String url) throws Exception {
        return mockMvc.perform(get(url).with(oauth2Login()
                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                }))).andReturn().getResponse();
    }

    private Map<String, Object> page(String email, String url) throws Exception {
        MockHttpServletResponse response = as(email, url);
        assertEquals(200, response.getStatus(), response.getContentAsString());
        return mapper.readValue(response.getContentAsString(), new TypeReference<Map<String, Object>>() {});
    }

    @SuppressWarnings("unchecked")
    private static List<Integer> cows(Map<String, Object> page) {
        List<Integer> cows = new ArrayList<>();
        for (Map<String, Object> profit : (List<Map<String, Object>>) page.get("content")) {
            cows.add((Integer) profit.get("numCows"));
        }
        return cows;
    }

    private void expectNewestFirstOnePageAtATime(String email, String url) throws Exception {
        Map<String, Object> first = page(email, url + "&pageSize=4&pageNumber=0");
        Map<String, Object> second = page(email, url + "&pageSize=4&pageNumber=1");
        Map<String, Object> pastTheEnd = page(email, url + "&pageSize=4&pageNumber=2");

        assertEquals(List.of(6, 5, 4, 3), cows(first));
        assertEquals(List.of(2, 1), cows(second));
        assertEquals(List.of(), cows(pastTheEnd));
        assertEquals(6, first.get("totalElements"));
        assertEquals(2, first.get("totalPages"));
        assertEquals(6, pastTheEnd.get("totalElements"));
    }

    @Test
    public void a_player_gets_their_own_profits_newest_first_one_page_at_a_time() throws Exception {
        expectNewestFirstOnePageAtATime("me@example.org", "/api/profits/paged/gameid?gameId=" + game.getId());
    }

    @Test
    public void an_admin_gets_a_players_profits_in_the_same_order() throws Exception {
        expectNewestFirstOnePageAtATime("admin@example.org",
                "/api/profits/paged?gameId=" + game.getId() + "&userId=" + player.getId());
    }

    // The play page asks for five profits at a time.
    @Test
    public void the_first_page_of_five_has_the_five_latest_profits() throws Exception {
        Map<String, Object> first = page("me@example.org",
                "/api/profits/paged/gameid?pageNumber=0&pageSize=5&gameId=" + game.getId());

        assertEquals(List.of(6, 5, 4, 3, 2), cows(first));
    }

    @Test
    public void a_negative_page_number_or_a_page_size_below_one_is_refused() throws Exception {
        String url = "/api/profits/paged/gameid?gameId=" + game.getId();

        assertEquals(400, as("me@example.org", url + "&pageNumber=-1&pageSize=5").getStatus());
        assertEquals(400, as("me@example.org", url + "&pageNumber=0&pageSize=0").getStatus());
    }
}
