package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.LocalDateTime;
import java.util.List;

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

import edu.ucsb.cs156.happiercows.entities.ChatMessage;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.ChatMessageRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;

// A player may see only their own numbers (see issue #467). This asks for
// everything that a player's pages ask for, against a real database, and looks
// for the numbers of another player in the answers.
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Import(TestConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class OwnNumbersOnlyIT {

    private static final String OTHER_WEALTH = "7654.25";

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired GameRepository gameRepository;
    @Autowired FarmerRepository farmerRepository;
    @Autowired ChatMessageRepository chatMessageRepository;

    private Game game;

    @BeforeEach
    void setUp() {
        game = gameRepository.save(Game.builder()
                .name("Privacy test game")
                .startingDate(LocalDateTime.now().minusDays(1))
                .lastDate(LocalDateTime.now().plusDays(1))
                .showChat(true)
                .showLeaderboard(true)
                .showHistogramSection(true)
                .showFarmerLeaderboardSection(true)
                .build());

        User other = join("other@example.org", "Other Player", Double.parseDouble(OTHER_WEALTH), 40);
        join("me@example.org", "This Player", 100, 5);
        join("third@example.org", "Third Player", 200, 20);
        userRepository.save(User.builder().email("outsider@example.org").fullName("Outsider").build());
        userRepository.save(User.builder().email("admin@example.org").fullName("Admin").admin(true).build());

        chatMessageRepository.save(ChatMessage.builder()
                .gameId(game.getId()).userId(other.getId()).message("Hello from the other player").build());
    }

    private User join(String email, String name, double wealth, int cows) {
        User user = userRepository.save(User.builder().email(email).fullName(name).build());
        farmerRepository.save(Farmer.builder().user(user).game(game).username(name)
                .totalWealth(wealth).numOfCows(cows).cowHealth(100).build());
        return user;
    }

    private MockHttpServletResponse as(String email, String role, String url) throws Exception {
        return mockMvc.perform(get(url + game.getId()).with(oauth2Login()
                .authorities(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority(role))
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                }))).andReturn().getResponse();
    }

    private MockHttpServletResponse asPlayer(String url) throws Exception {
        return as("me@example.org", "ROLE_USER", url);
    }

    @Test
    public void a_player_never_gets_the_numbers_of_another_player() throws Exception {
        assertEquals(403, asPlayer("/api/farmer/game/all?gameId=").getStatus());

        for (String url : List.of(
                "/api/farmer/forcurrentuser?gameId=",
                "/api/chat/get?page=0&size=10&gameId=",
                "/api/game/plus?id=",
                "/api/game/numcows?gameId=",
                "/api/game/timeseries?commonId=",
                "/api/herds/forcurrentuser?gameId=",
                "/api/profits/all/gameid?gameId=")) {
            MockHttpServletResponse response = asPlayer(url);
            assertEquals(200, response.getStatus(), url);
            assertFalse(response.getContentAsString().contains(OTHER_WEALTH), url);
        }
    }

    @Test
    public void the_chat_shows_who_wrote_a_message() throws Exception {
        String chat = asPlayer("/api/chat/get?page=0&size=10&gameId=").getContentAsString();

        assertTrue(chat.contains("Hello from the other player"), chat);
        assertTrue(chat.contains("\"username\":\"Other Player\""), chat);
        assertFalse(chat.contains("Third Player"), "only the names of people who wrote a message: " + chat);
    }

    // No messages means that there are no authors to look up.
    @Test
    public void the_chat_works_when_it_is_empty() throws Exception {
        chatMessageRepository.deleteAll();

        MockHttpServletResponse response = asPlayer("/api/chat/get?page=0&size=10&gameId=");

        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"content\":[]"), response.getContentAsString());
    }

    @Test
    public void the_histogram_is_for_players_in_the_game_while_it_is_shown() throws Exception {
        String numCows = "/api/game/numcows?gameId=";
        assertEquals("[5,20,40]", asPlayer(numCows).getContentAsString());
        assertEquals(404, as("outsider@example.org", "ROLE_USER", numCows).getStatus());

        game.setShowHistogramSection(false);
        gameRepository.save(game);
        assertEquals(403, asPlayer(numCows).getStatus());
    }

    @Test
    public void an_admin_gets_everyones_numbers() throws Exception {
        MockHttpServletResponse response =
                as("admin@example.org", "ROLE_ADMIN", "/api/farmer/game/all?gameId=");

        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().contains(OTHER_WEALTH));
        assertTrue(response.getContentAsString().contains("Third Player"));
    }
}
