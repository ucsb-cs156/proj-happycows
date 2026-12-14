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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import org.junit.jupiter.api.AfterEach;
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
import edu.ucsb.cs156.happiercows.jobs.MilkTheCowsJobFactory;
import edu.ucsb.cs156.happiercows.jobs.SetCowHealthJobFactory;
import edu.ucsb.cs156.happiercows.jobs.UpdateCowHealthJobFactory;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.HerdRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;
import edu.ucsb.cs156.jobs.entities.Job;
import edu.ucsb.cs156.jobs.services.JobContext;
import edu.ucsb.cs156.jobs.services.JobContextConsumer;

// A farmer buys or sells cows while a job is changing the farms of their game
// (see issue #401). The jobs that update cow health, set cow health and milk
// the cows each list the farmers of a game, and then change and save them one
// at a time. The purchase or sale must still be counted after the job has
// saved that farmer.
//
// Each test runs a job against a real H2 database with two farmers in one
// game, and sends one request from another thread at a chosen point in the
// job's run.
@ExtendWith(SpringExtension.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // A request waiting its turn for a farmer must not give up while the
        // test holds the job back.
        properties = "spring.datasource.url=jdbc:h2:mem:${random.uuid};LOCK_TIMEOUT=10000")
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Import(TestConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class JobConcurrencyIT {

    private static final long WAIT_FOR_REQUEST_MS = 500;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    GameRepository gameRepository;

    @SpyBean
    FarmerRepository farmerRepository;

    @SpyBean
    HerdRepository herdRepository;

    @Autowired
    UpdateCowHealthJobFactory updateCowHealthJobFactory;

    @Autowired
    SetCowHealthJobFactory setCowHealthJobFactory;

    @Autowired
    MilkTheCowsJobFactory milkTheCowsJobFactory;

    private final ExecutorService otherThread = Executors.newSingleThreadExecutor();

    // The farmer who sent the request during the job, and the response.
    private User requester;
    private Future<Integer> response;

    private User user1;
    private User user2;
    private Game game;

    // Each of the two farmers starts every test with $50 and one herd of 5
    // cows at 100 health. Cows cost $10, and the game is far below its
    // capacity, so a cow health update leaves health at 100.
    @BeforeEach
    void setUp() throws Exception {
        game = gameRepository.save(Game.builder()
                .name("Concurrency test game")
                .cowPrice(10)
                .milkPrice(1)
                .startingBalance(100)
                .carryingCapacity(100)
                .capacityPerUser(50)
                .degradationRate(0.01)
                .startingDate(LocalDateTime.now().minusDays(1))
                .lastDate(LocalDateTime.now().plusDays(1))
                .build());
        user1 = joinAndBuyFiveCows("user1@example.org", "Fake user 1");
        user2 = joinAndBuyFiveCows("user2@example.org", "Fake user 2");
    }

    private User joinAndBuyFiveCows(String email, String fullName) throws Exception {
        User user = userRepository.save(User.builder().email(email).fullName(fullName).build());
        farmerRepository.save(Farmer.builder()
                .user(user)
                .game(game)
                .username(fullName)
                .totalWealth(100)
                .numOfCows(0)
                .cowHealth(100)
                .build());
        mockMvc.perform(buy(user, 5)).andExpect(status().isOk());
        return user;
    }

    @AfterEach
    void stopOtherThread() {
        otherThread.shutdownNow();
    }

    private Farmer farmer(User user) {
        return farmerRepository.findByGameIdAndUserId(game.getId(), user.getId()).orElseThrow();
    }

    private List<Herd> herds(User user) {
        List<Herd> herds = new ArrayList<>();
        herdRepository.findByGameIdAndUserId(game.getId(), user.getId()).forEach(herds::add);
        return herds;
    }

    private int cowsInHerds(User user) {
        return herds(user).stream().mapToInt(Herd::getNumCows).sum();
    }

    private User userWithId(long userId) {
        return userId == user1.getId() ? user1 : user2;
    }

    private User otherUser(long userId) {
        return userId == user1.getId() ? user2 : user1;
    }

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request
                .with(csrf())
                .with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                        .attributes(attributes -> {
                            attributes.put("email", user.getEmail());
                            attributes.put("email_verified", true);
                        }));
    }

    private MockHttpServletRequestBuilder buy(User user, int numCows) {
        return as(user, put("/api/farmer/buy?gameId=" + game.getId() + "&numCows=" + numCows));
    }

    private MockHttpServletRequestBuilder buyThreeCows(User user) {
        return buy(user, 3);
    }

    // Sells from the one herd the farmer has at the start of each test.
    private MockHttpServletRequestBuilder sellTwoCows(User user) {
        return as(user, put("/api/farmer/sell?gameId=" + game.getId())
                .contentType("application/json")
                .content("{\"" + herds(user).get(0).getId() + "\": 2}"));
    }

    private void run(JobContextConsumer job) throws Exception {
        job.accept(new JobContext(null, Job.builder().build()));
    }

    // The spy of a repository passes each call on to the real repository
    // through its default answer; callRealMethod() does not work on it.
    private static Answer<?> real(Object repositorySpy) {
        return mockingDetails(repositorySpy).getMockCreationSettings().getDefaultAnswer();
    }

    private void sendFromOtherThread(User user, Function<User, MockHttpServletRequestBuilder> request) {
        requester = user;
        MockHttpServletRequestBuilder builtRequest = request.apply(user);
        response = otherThread.submit(() -> mockMvc.perform(builtRequest).andReturn().getResponse().getStatus());
    }

    // The request is sent, and finishes, while the job is saving the first
    // farmer it works on. It is sent by the other farmer, whom the job has
    // listed but not yet reached. In a real game this is the time a job
    // spends on the farmers that come before a given farmer.
    private void sendFromAFarmerTheJobHasNotReachedYet(Function<User, MockHttpServletRequestBuilder> request) {
        Answer<?> realRepository = real(farmerRepository);
        AtomicBoolean firstSave = new AtomicBoolean(true);
        doAnswer(invocation -> {
            if (firstSave.getAndSet(false)) {
                Farmer beingSaved = invocation.getArgument(0);
                sendFromOtherThread(otherUser(beingSaved.getUserId()), request);
                response.get(10, TimeUnit.SECONDS);
            }
            return realRepository.answer(invocation);
        }).when(farmerRepository).save(any());
    }

    // The request is sent by the farmer the job is working on, when the job
    // has read their herds and is about to save the first one. The job goes
    // on when the request has finished or, when the request has to wait for
    // the job, after a short wait.
    private void sendFromTheFarmerTheJobIsWorkingOn(Function<User, MockHttpServletRequestBuilder> request) {
        Answer<?> realRepository = real(herdRepository);
        AtomicBoolean firstSave = new AtomicBoolean(true);
        doAnswer(invocation -> {
            if (firstSave.getAndSet(false)) {
                Herd beingSaved = invocation.getArgument(0);
                sendFromOtherThread(userWithId(beingSaved.getFarmer().getUserId()), request);
                try {
                    response.get(WAIT_FOR_REQUEST_MS, TimeUnit.MILLISECONDS);
                } catch (TimeoutException e) {
                    // The request is waiting for the job to finish this farm.
                }
            }
            return realRepository.answer(invocation);
        }).when(herdRepository).save(any());
    }

    private void assertRequestSucceeded() throws Exception {
        assertEquals(200, response.get(10, TimeUnit.SECONDS));
    }

    private void assertPurchaseOfThreeWasCounted(double expectedMoney) throws Exception {
        assertRequestSucceeded();
        Farmer farmer = farmer(requester);
        assertAll(
                () -> assertEquals(8, cowsInHerds(requester), "cows in herds"),
                () -> assertEquals(8, farmer.getNumOfCows(), "farmer's number of cows"),
                () -> assertEquals(8, farmer.getCowsBought(), "cows bought"),
                () -> assertEquals(expectedMoney, farmer.getTotalWealth(), "money"),
                () -> assertEquals(2, farmer.getLastHerdNumber(), "last herd number"));
    }

    private void assertSaleOfTwoWasCounted() throws Exception {
        assertRequestSucceeded();
        Farmer farmer = farmer(requester);
        assertAll(
                () -> assertEquals(3, cowsInHerds(requester), "cows in herds"),
                () -> assertEquals(3, farmer.getNumOfCows(), "farmer's number of cows"),
                () -> assertEquals(2, farmer.getCowsSold(), "cows sold"),
                () -> assertEquals(70.0, farmer.getTotalWealth(), "money"));
    }

    @Test
    public void a_purchase_made_during_a_cow_health_update_is_still_paid_for() throws Exception {
        sendFromAFarmerTheJobHasNotReachedYet(this::buyThreeCows);

        run(updateCowHealthJobFactory.create());

        assertPurchaseOfThreeWasCounted(20.0);
    }

    @Test
    public void a_sale_made_during_a_cow_health_update_is_still_paid_out() throws Exception {
        sendFromAFarmerTheJobHasNotReachedYet(this::sellTwoCows);

        run(updateCowHealthJobFactory.create());

        assertSaleOfTwoWasCounted();
    }

    @Test
    public void a_sale_made_while_the_farm_itself_is_being_updated_is_kept() throws Exception {
        sendFromTheFarmerTheJobIsWorkingOn(this::sellTwoCows);

        run(updateCowHealthJobFactory.create());

        assertSaleOfTwoWasCounted();
    }

    @Test
    public void a_purchase_made_while_cow_health_is_being_set_is_still_paid_for() throws Exception {
        sendFromAFarmerTheJobHasNotReachedYet(this::buyThreeCows);

        run(setCowHealthJobFactory.create(game.getId(), 100.0));

        assertPurchaseOfThreeWasCounted(20.0);
    }

    @Test
    public void a_purchase_made_during_milking_is_still_paid_for() throws Exception {
        sendFromAFarmerTheJobHasNotReachedYet(this::buyThreeCows);

        run(milkTheCowsJobFactory.create());

        // $50, less $30 for 3 cows, plus $8 for milking 8 cows at 100 health.
        assertPurchaseOfThreeWasCounted(28.0);
    }
}
