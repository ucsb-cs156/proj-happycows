package edu.ucsb.cs156.happiercows.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;

@DataJpaTest
public class FarmerRepositoryTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    private User one;
    private User two;
    private User three;
    private Game game;
    private Game otherGame;

    @BeforeEach
    void setUp() {
        one = userRepository.save(User.builder().email("one@ucsb.edu").build());
        two = userRepository.save(User.builder().email("two@ucsb.edu").build());
        three = userRepository.save(User.builder().email("three@ucsb.edu").build());
        game = gameRepository.save(Game.builder().name("game").lastDate(LocalDateTime.now()).build());
        otherGame = gameRepository.save(Game.builder().name("other game").lastDate(LocalDateTime.now()).build());
        farmerRepository.save(Farmer.builder().user(one).game(game).username("one").build());
        farmerRepository.save(Farmer.builder().user(two).game(game).username("two").build());
        farmerRepository.save(Farmer.builder().user(one).game(otherGame).username("one, other game").build());
        farmerRepository.save(Farmer.builder().user(three).game(otherGame).username("three, other game").build());
    }

    private Set<String> usernames(List<User> users) {
        Set<String> result = new HashSet<>();
        farmerRepository.findByGameIdAndUserIdIn(game.getId(), users.stream().map(User::getId).toList())
                .forEach(farmer -> result.add(farmer.getUsername()));
        return result;
    }

    @Test
    void finds_the_farmers_of_the_given_users_in_the_given_game_only() {
        assertEquals(Set.of("one"), usernames(List.of(one)));
        assertEquals(Set.of("one", "two"), usernames(List.of(one, two, three)));
        assertEquals(Set.of(), usernames(List.of(three)));
    }

    @Test
    void finds_nobody_when_there_are_no_users() {
        assertEquals(Set.of(), usernames(List.of()));
    }
}
