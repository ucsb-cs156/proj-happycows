package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockingDetails;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.stubbing.Answer;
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

// Two requests that change the same farm at the same time (see issue #399).
// Buying and selling each read the farmer, work out the new money and cow
// totals, and write the farmer back. If two requests both read the farmer
// before either writes, the second write replaces the first, while both
// requests' changes to the herds are kept.
//
// These tests run two requests in two threads against a real H2 database, and
// hold each request at the point where it has read the farmer but not yet
// written anything, until the other request has got there too (or, when the
// requests correctly take turns, until a short wait runs out).
@ExtendWith(SpringExtension.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // A request waiting its turn for a farmer must not give up while the
        // test holds the other request back.
        properties = "spring.datasource.url=jdbc:h2:mem:${random.uuid};LOCK_TIMEOUT=10000")
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Import(TestConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class FarmerConcurrencyIT {

    private static final long WAIT_FOR_OTHER_REQUEST_MS = 500;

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
                .name("Concurrency test game")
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

    private int cowsInHerds() {
        return herds().stream().mapToInt(Herd::getNumCows).sum();
    }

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

    private MockHttpServletRequestBuilder sell(Herd herd, int numCows) {
        return asFarmer(put("/api/farmer/sell?gameId=" + game.getId())
                .contentType("application/json")
                .content("{\"" + herd.getId() + "\": " + numCows + "}"));
    }

    // Both buying and selling look up the farmer's herds right after reading
    // the farmer and before writing anything. Each of the next two requests
    // is held there until the other one arrives, or the wait runs out.
    private void holdEachRequestAfterItHasReadTheFarmer() {
        CountDownLatch bothHaveReadTheFarmer = new CountDownLatch(2);
        // The spy of a repository passes each call on to the real repository
        // through its default answer; callRealMethod() does not work on it.
        Answer<?> realRepository =
                mockingDetails(herdRepository).getMockCreationSettings().getDefaultAnswer();
        doAnswer(invocation -> {
            bothHaveReadTheFarmer.countDown();
            bothHaveReadTheFarmer.await(WAIT_FOR_OTHER_REQUEST_MS, TimeUnit.MILLISECONDS);
            return realRepository.answer(invocation);
        }).when(herdRepository).findByGameIdAndUserId(any(), any());
    }

    // Sends the two requests at the same time, and checks that both succeed.
    private void sendTogether(MockHttpServletRequestBuilder first, MockHttpServletRequestBuilder second)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Integer>> requests = List.of(
                    () -> mockMvc.perform(first).andReturn().getResponse().getStatus(),
                    () -> mockMvc.perform(second).andReturn().getResponse().getStatus());
            for (Future<Integer> response : pool.invokeAll(requests)) {
                assertEquals(200, response.get());
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    public void two_purchases_at_the_same_time_are_both_paid_for() throws Exception {
        holdEachRequestAfterItHasReadTheFarmer();

        sendTogether(buy(3), buy(3));

        // 6 cows at $10: the farmer must have paid for all of the cows that
        // are in their herds.
        Farmer farmer = farmer();
        assertAll(
                () -> assertEquals(6, cowsInHerds(), "cows in herds"),
                () -> assertEquals(6, farmer.getNumOfCows(), "farmer's number of cows"),
                () -> assertEquals(6, farmer.getCowsBought(), "cows bought"),
                () -> assertEquals(40.0, farmer.getTotalWealth(), "money"),
                () -> assertEquals(
                        List.of(1, 2), herds().stream().map(Herd::getHerdNumber).toList(), "herd numbers"));
    }

    @Test
    public void a_purchase_and_a_sale_at_the_same_time_are_both_counted() throws Exception {
        // One herd of 5 cows at 100 health, leaving $50.
        mockMvc.perform(buy(5)).andExpect(status().isOk());
        Herd herd1 = herds().get(0);
        holdEachRequestAfterItHasReadTheFarmer();

        // Buy 3 for $30, and sell 2 at 100 health for $20.
        sendTogether(buy(3), sell(herd1, 2));

        Farmer farmer = farmer();
        assertAll(
                () -> assertEquals(6, cowsInHerds(), "cows in herds"),
                () -> assertEquals(6, farmer.getNumOfCows(), "farmer's number of cows"),
                () -> assertEquals(8, farmer.getCowsBought(), "cows bought"),
                () -> assertEquals(2, farmer.getCowsSold(), "cows sold"),
                () -> assertEquals(40.0, farmer.getTotalWealth(), "money"));
    }
}
