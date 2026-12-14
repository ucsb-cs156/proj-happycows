package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Herd;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.HerdRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;

// Buying cows changes two tables: the farmer (money and cow totals) and a new
// row in herds. FarmerControllerTests mocks the repositories, so it cannot
// show whether the two changes succeed or fail together (see issue #389).
// This runs the buy endpoint against a real H2 database with a real
// transaction manager, the same way the deployed app does.
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Import(TestConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class FarmerBuyIT {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    GameRepository gameRepository;

    @Autowired
    FarmerRepository farmerRepository;

    @SpyBean
    HerdRepository herdRepository;

    private User user;
    private Game game;

    @BeforeEach
    void setUp() {
        user = userRepository.save(User.builder().email("user@example.org").fullName("Fake user").build());

        game = gameRepository.save(Game.builder()
                .name("Buy test game")
                .cowPrice(10)
                .milkPrice(1)
                .startingBalance(100)
                .startingDate(LocalDateTime.now().minusDays(1))
                .lastDate(LocalDateTime.now().plusDays(1))
                .build());

        farmerRepository.save(Farmer.builder()
                .user(user)
                .game(game)
                .username("Fake user")
                .totalWealth(100)
                .numOfCows(0)
                .cowHealth(100)
                .build());
    }

    private Farmer farmer() {
        return farmerRepository.findByGameIdAndUserId(game.getId(), user.getId()).orElseThrow();
    }

    private List<Herd> herds() {
        List<Herd> herds = new ArrayList<>();
        herdRepository.findByGameIdAndUserId(game.getId(), user.getId()).forEach(herds::add);
        return herds;
    }

    // Signs a request in through OAuth as the user saved in setUp. The real
    // CurrentUserService finds the user by this email.
    private MockHttpServletRequestBuilder asFarmer(MockHttpServletRequestBuilder request) {
        return request
                .with(csrf())
                .with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                        .attributes(attributes -> {
                            attributes.put("email", user.getEmail());
                            attributes.put("email_verified", true);
                        }));
    }

    private MockHttpServletRequestBuilder buy(int numCows) {
        return asFarmer(put("/api/farmer/buy?gameId=" + game.getId() + "&numCows=" + numCows));
    }

    private MockHttpServletRequestBuilder buyThreeCows() {
        return buy(3);
    }

    // A request to sell numCows cows from one herd.
    private MockHttpServletRequestBuilder sell(Herd herd, int numCows) {
        return asFarmer(put("/api/farmer/sell?gameId=" + game.getId())
                .contentType("application/json")
                .content("{\"" + herd.getId() + "\": " + numCows + "}"));
    }

    private List<Integer> herdNumbers() {
        return herds().stream().map(Herd::getHerdNumber).toList();
    }

    @Test
    public void buying_saves_both_the_farmer_and_the_new_herd() throws Exception {
        mockMvc.perform(buyThreeCows()).andExpect(status().isOk());

        Farmer farmer = farmer();
        assertEquals(70.0, farmer.getTotalWealth());
        assertEquals(3, farmer.getNumOfCows());
        assertEquals(3, farmer.getCowsBought());
        assertEquals(100.0, farmer.getCowHealth());

        List<Herd> herds = herds();
        assertEquals(1, herds.size());
        assertEquals(1, herds.get(0).getHerdNumber());
        assertEquals(3, herds.get(0).getNumCows());
        assertEquals(100.0, herds.get(0).getHealth());
    }

    // See issue #396: a new herd used to get the highest number among the
    // farmer's current herds plus one, so the number of a herd that was gone
    // was given out again.
    @Test
    public void a_herd_number_is_not_reused_after_that_herd_is_sold() throws Exception {
        mockMvc.perform(buy(3)).andExpect(status().isOk());
        mockMvc.perform(buy(2)).andExpect(status().isOk());
        assertEquals(List.of(1, 2), herdNumbers());

        // Selling every cow in Herd #2 removes that herd.
        Herd herd2 = herds().get(1);
        mockMvc.perform(sell(herd2, 2)).andExpect(status().isOk());
        assertEquals(List.of(1), herdNumbers());

        mockMvc.perform(buy(1)).andExpect(status().isOk());
        assertEquals(List.of(1, 3), herdNumbers());
    }

    @Test
    public void herd_numbers_continue_after_a_farmer_has_sold_every_herd() throws Exception {
        mockMvc.perform(buy(3)).andExpect(status().isOk());
        mockMvc.perform(sell(herds().get(0), 3)).andExpect(status().isOk());
        assertEquals(List.of(), herdNumbers());

        mockMvc.perform(buy(1)).andExpect(status().isOk());
        assertEquals(List.of(2), herdNumbers());
    }

    @Test
    public void when_the_new_herd_cannot_be_saved_the_farmer_is_left_unchanged() throws Exception {
        doThrow(new IllegalStateException("simulated failure saving the herd"))
                .when(herdRepository).save(any());

        assertThrows(Exception.class, () -> mockMvc.perform(buyThreeCows()));

        // The farmer must not have paid for, or be counted as owning, cows
        // that are in no herd.
        Farmer farmer = farmer();
        assertEquals(100.0, farmer.getTotalWealth());
        assertEquals(0, farmer.getNumOfCows());
        assertEquals(0, farmer.getCowsBought());
        assertEquals(100.0, farmer.getCowHealth());
        assertEquals(0, herds().size());
    }
}
