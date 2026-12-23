package edu.ucsb.cs156.happiercows.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import edu.ucsb.cs156.happiercows.entities.BannedWord;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.repositories.BannedWordRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;

// Instructors can manage the one list of banned words, as admins can (see
// issue #498). Whether somebody is an instructor comes from the database, so
// only this shows that a real instructor gets in and a real player doesn't.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class BannedWordsIT {

    private static final String INSTRUCTOR = "ines@example.org";
    private static final String PLAYER = "pat@example.org";

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired BannedWordRepository bannedWordRepository;

    @BeforeEach
    void setUp() {
        userRepository.save(User.builder().email(INSTRUCTOR).fullName("Ines Instructor").instructor(true).build());
        userRepository.save(User.builder().email(PLAYER).fullName("Pat Player").build());
    }

    private ResultActions as(String email, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(csrf()).with(oauth2Login()
                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                .attributes(attributes -> {
                    attributes.put("email", email);
                    attributes.put("email_verified", true);
                })));
    }

    @Test
    void an_instructor_can_list_add_and_remove_banned_words() throws Exception {
        as(INSTRUCTOR, post("/api/admin/bannedwords/post").param("word", "Darn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.word").value("darn"));
        long id = bannedWordRepository.findByWord("darn").get().getId();

        as(INSTRUCTOR, get("/api/admin/bannedwords/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].word").value("darn"));

        as(INSTRUCTOR, delete("/api/admin/bannedwords").param("id", String.valueOf(id)))
                .andExpect(status().isOk());
        assertEquals(0, bannedWordRepository.count());
    }

    @Test
    void a_player_can_t_see_or_change_the_banned_words() throws Exception {
        BannedWord word = bannedWordRepository.save(BannedWord.builder().word("heck").build());

        as(PLAYER, get("/api/admin/bannedwords/all")).andExpect(status().isForbidden());
        as(PLAYER, post("/api/admin/bannedwords/post").param("word", "darn")).andExpect(status().isForbidden());
        as(PLAYER, delete("/api/admin/bannedwords").param("id", String.valueOf(word.getId())))
                .andExpect(status().isForbidden());

        assertEquals(1, bannedWordRepository.count());
        assertTrue(bannedWordRepository.findByWord("darn").isEmpty());
    }
}
