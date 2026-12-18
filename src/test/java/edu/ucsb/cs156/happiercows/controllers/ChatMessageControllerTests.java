package edu.ucsb.cs156.happiercows.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.eq;

import static org.mockito.ArgumentMatchers.any;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.never;

import edu.ucsb.cs156.happiercows.repositories.BannedWordRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.testconfig.TestConfig;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import edu.ucsb.cs156.happiercows.entities.BannedWord;
import edu.ucsb.cs156.happiercows.entities.User;
import org.mockito.ArgumentCaptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.repositories.ChatMessageRepository;
import edu.ucsb.cs156.happiercows.entities.ChatMessage;

import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.services.ProfanityFilterService;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@WebMvcTest(controllers = ChatMessageController.class)
// The real filter, so these tests check the censored message and the cooldown together
@Import(ProfanityFilterService.class)
public class ChatMessageControllerTests extends ControllerTestCase {
    
    @MockBean
    ChatMessageRepository chatMessageRepository;

    @MockBean
    FarmerRepository farmerRepository;

    @MockBean
    UserRepository userRepository;

    @MockBean
    BannedWordRepository bannedWordRepository;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    GameAccessService gameAccessService;

    @Autowired
    ObjectMapper mapper;

    //* */ get tests
    @WithMockUser(roles = {"USER"})
    @Test
    public void userInGameCanGetChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        Long userId = 1L;
        int page = 0;
        int size = 10;

        ChatMessage chatMessage1 = ChatMessage.builder().id(1L).gameId(gameId).userId(userId).build();
        ChatMessage chatMessage2 = ChatMessage.builder().id(2L).gameId(gameId).userId(userId).build();

        Page<ChatMessage> pageOfChatMessages = new PageImpl<ChatMessage>(Arrays.asList(chatMessage1, chatMessage2));

        when(chatMessageRepository.findByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()))).thenReturn(pageOfChatMessages);
        
        Farmer farmer = Farmer.builder()
                .game(Game.builder().showChat(true).build())
                .build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));


        // act
        MvcResult response = mockMvc.perform(get("/api/chat/get?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()));
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(pageOfChatMessages);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanGetChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        Long userId = 1L;
        int page = 0;
        int size = 10;

        ChatMessage chatMessage1 = ChatMessage.builder().id(1L).gameId(gameId).userId(userId).build();
        ChatMessage chatMessage2 = ChatMessage.builder().id(2L).gameId(gameId).userId(userId).build();

        Page<ChatMessage> pageOfChatMessages = new PageImpl<ChatMessage>(Arrays.asList(chatMessage1, chatMessage2));

        when(chatMessageRepository.findByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()))).thenReturn(pageOfChatMessages);
        
        // act
        MvcResult response = mockMvc.perform(get("/api/chat/get?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()));
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(pageOfChatMessages);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    // All three ways to read the chat add the names of the authors, and nothing else about them.
    @WithMockUser(roles = {"ADMIN"})
    @ParameterizedTest
    @ValueSource(strings = {"/api/chat/get", "/api/chat/admin/get", "/api/chat/admin/hidden"})
    public void messagesHaveTheNamesOfTheirAuthors(String url) throws Exception {

        // arrange
        PageRequest pageRequest = PageRequest.of(0, 10, Sort.by("timestamp").descending());
        Page<ChatMessage> messages = new PageImpl<ChatMessage>(Arrays.asList(
                ChatMessage.builder().id(1L).gameId(1L).userId(5L).message("Moo").build(),
                ChatMessage.builder().id(2L).gameId(1L).userId(7L).message("Oink").build(),
                ChatMessage.builder().id(3L).gameId(1L).userId(5L).message("Baa").build()),
                pageRequest, 3);
        when(chatMessageRepository.findByGameId(1L, pageRequest)).thenReturn(messages);
        when(chatMessageRepository.findAllByGameId(1L, pageRequest)).thenReturn(messages);
        when(chatMessageRepository.findByGameIdAndHidden(1L, pageRequest)).thenReturn(messages);

        // The author of message 2 is no longer in the game
        Farmer author = Farmer.builder()
                .user(User.builder().id(5L).email("cgaucho@ucsb.edu").build())
                .username("Chris Gaucho").totalWealth(7654.25).numOfCows(4321).build();
        when(farmerRepository.findByGameIdAndUserIdIn(1L, Set.of(5L, 7L))).thenReturn(List.of(author));

        // act
        MvcResult response = mockMvc.perform(get(url + "?gameId=1&page=0&size=10"))
            .andExpect(status().isOk()).andReturn();

        // assert
        JsonNode body = mapper.readTree(response.getResponse().getContentAsString());
        assertEquals(3, body.get("totalElements").asInt());
        JsonNode first = body.get("content").get(0);
        assertEquals("Moo", first.get("message").asText());
        assertEquals("Chris Gaucho", first.get("username").asText());
        assertEquals("Chris Gaucho", body.get("content").get(2).get("username").asText());
        assertFalse(body.get("content").get(1).has("username"));

        // a message has the fields of a ChatMessage and the name, and nothing else
        Set<String> expectedFields = new HashSet<>();
        mapper.valueToTree(messages.getContent().get(0)).fieldNames().forEachRemaining(expectedFields::add);
        expectedFields.add("username");
        Set<String> actualFields = new HashSet<>();
        first.fieldNames().forEachRemaining(actualFields::add);
        assertEquals(expectedFields, actualFields);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userNotInGameCannotGetChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        Long userId = 1L;
        int page = 0;
        int size = 10;

        ChatMessage chatMessage1 = ChatMessage.builder().id(1L).gameId(gameId).userId(userId).build();
        ChatMessage chatMessage2 = ChatMessage.builder().id(2L).gameId(gameId).userId(userId).build();

        Page<ChatMessage> pageOfChatMessages = new PageImpl<ChatMessage>(Arrays.asList(chatMessage1, chatMessage2));

        when(chatMessageRepository.findByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()))).thenReturn(pageOfChatMessages);
        
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.empty());

        // act
        mockMvc.perform(get("/api/chat/get?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isForbidden()).andReturn();
        
        // assert
        verify(chatMessageRepository, times(0)).findByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()));

    }
    
    //* */ admin/get tests
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanGetAllChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        int page = 0;
        int size = 10;

        ChatMessage chatMessage1 = ChatMessage.builder().id(1L).gameId(gameId).build();
        ChatMessage chatMessage2 = ChatMessage.builder().id(2L).gameId(gameId).build();

        Page<ChatMessage> pageOfChatMessages = new PageImpl<ChatMessage>(Arrays.asList(chatMessage1, chatMessage2));

        when(chatMessageRepository.findAllByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()))).thenReturn(pageOfChatMessages);

        // act
        MvcResult response = mockMvc.perform(get("/api/chat/admin/get?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findAllByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()));
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(pageOfChatMessages);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotUseAdminGetAPIEndpoint() throws Exception {
        
        // arrange
        Long gameId = 1L;
        int page = 0;
        int size = 10;

        ChatMessage chatMessage1 = ChatMessage.builder().id(1L).gameId(gameId).build();
        ChatMessage chatMessage2 = ChatMessage.builder().id(2L).gameId(gameId).build();

        Page<ChatMessage> pageOfChatMessages = new PageImpl<ChatMessage>(Arrays.asList(chatMessage1, chatMessage2));

        when(chatMessageRepository.findAllByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()))).thenReturn(pageOfChatMessages);

        // act
        mockMvc.perform(get("/api/chat/admin/get?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isForbidden()).andReturn();

        // assert
        verify(chatMessageRepository, times(0)).findAllByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()));
    }

    //* */ admin/hidden tests
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanGetHiddenChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        int page = 0;
        int size = 10;

        ChatMessage chatMessage1 = ChatMessage.builder().id(1L).gameId(gameId).hidden(true).build();
        ChatMessage chatMessage2 = ChatMessage.builder().id(2L).gameId(gameId).hidden(true).build();

        Page<ChatMessage> pageOfChatMessages = new PageImpl<ChatMessage>(Arrays.asList(chatMessage1, chatMessage2));

        when(chatMessageRepository.findByGameIdAndHidden(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()))).thenReturn(pageOfChatMessages);

        // act
        MvcResult response = mockMvc.perform(get("/api/chat/admin/hidden?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findByGameIdAndHidden(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()));
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(pageOfChatMessages);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotGetHiddenChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        int page = 0;
        int size = 10;

        ChatMessage chatMessage1 = ChatMessage.builder().id(1L).gameId(gameId).hidden(true).build();
        ChatMessage chatMessage2 = ChatMessage.builder().id(2L).gameId(gameId).hidden(true).build();

        Page<ChatMessage> pageOfChatMessages = new PageImpl<ChatMessage>(Arrays.asList(chatMessage1, chatMessage2));

        when(chatMessageRepository.findByGameIdAndHidden(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()))).thenReturn(pageOfChatMessages);

        // act
        mockMvc.perform(get("/api/chat/admin/hidden?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isForbidden()).andReturn();

        // assert
        verify(chatMessageRepository, times(0)).findByGameIdAndHidden(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending()));
    }

    //* */ post tests
    @WithMockUser(roles = {"USER"})
    @Test
    public void userInGameCanPostChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        Long userId = 1L;
        String content = "Hello world!";

        ChatMessage chatMessage = ChatMessage.builder().id(0L).gameId(gameId).userId(userId).message(content).build();

        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(chatMessage);
        
        Farmer farmer = Farmer.builder()
                .game(Game.builder().showChat(true).build())
                .build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        //act 
        MvcResult response = mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", gameId, content).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).save(any(ChatMessage.class));
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(chatMessage);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userNotInGameCannotPostChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        Long userId = 1L;
        String content = "Hello world!";

        ChatMessage chatMessage = ChatMessage.builder().id(0L).gameId(gameId).userId(userId).message(content).build();

        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(chatMessage);
        
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.empty());

        //act 
        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", gameId, content).with(csrf()))
            .andExpect(status().isForbidden()).andReturn();

        // assert
        verify(chatMessageRepository, times(0)).save(any(ChatMessage.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanPostChatMessages() throws Exception {
        
        // arrange
        Long gameId = 1L;
        Long userId = 1L;
        String content = "Hello world!";

        ChatMessage chatMessage = ChatMessage.builder().id(0L).gameId(gameId).userId(userId).message(content).build();

        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(chatMessage);
        
        //act 
        MvcResult response = mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", gameId, content).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).save(any(ChatMessage.class));
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(chatMessage);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    //* */ censoring tests
    @WithMockUser(roles = {"USER"})
    @Test
    public void postedChatMessageIsSavedWithCensoredContent() throws Exception {

        // arrange
        Long gameId = 1L;
        Long userId = 1L;
        String content = "What the heck";
        String censoredContent = "What the ****";

        stubBannedWords("heck");
        when(chatMessageRepository.save(any(ChatMessage.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        Farmer farmer = Farmer.builder()
                .game(Game.builder().showChat(true).build())
                .build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        MvcResult response = mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", gameId, content).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(chatMessageRepository, times(1)).save(captor.capture());
        assertEquals(censoredContent, captor.getValue().getMessage());

        Map<String, Object> json = responseToJson(response);
        assertEquals(censoredContent, json.get("message"));
    }

    //* */ cooldown tests
    @WithMockUser(roles = {"USER"})
    @Test
    public void userOnCooldownCannotPostChatMessages() throws Exception {
        User u = User.builder().id(1L).chatCooldownUntil(Instant.now().plusSeconds(60)).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));

        MvcResult response = mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "hi").with(csrf()))
            .andExpect(status().isForbidden()).andReturn();

        verify(chatMessageRepository, times(0)).save(any(ChatMessage.class));
        Map<String, Object> json = responseToJson(response);
        assertEquals("You are on a chat cooldown for 60 more seconds", json.get("message"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userWithExpiredCooldownCanPostChatMessages() throws Exception {
        User u = User.builder().id(1L).chatCooldownUntil(Instant.now().minusSeconds(1)).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        Farmer farmer = Farmer.builder().game(Game.builder().showChat(true).build()).build();
        when(farmerRepository.findByGameIdAndUserId(1L, 1L)).thenReturn(Optional.of(farmer));

        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "hi").with(csrf()))
            .andExpect(status().isOk());

        verify(chatMessageRepository, times(1)).save(any(ChatMessage.class));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userWithNullCooldownCanPostChatMessages() throws Exception {
        User u = User.builder().id(1L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        Farmer farmer = Farmer.builder().game(Game.builder().showChat(true).build()).build();
        when(farmerRepository.findByGameIdAndUserId(1L, 1L)).thenReturn(Optional.of(farmer));

        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "hi").with(csrf()))
            .andExpect(status().isOk());

        verify(chatMessageRepository, times(1)).save(any(ChatMessage.class));
    }

    //* */ banned word cooldown tests
    private void stubBannedWords(String... words) {
        when(bannedWordRepository.findAll()).thenReturn(
            Arrays.stream(words).map(w -> BannedWord.builder().word(w).build()).toList());
    }

    private void stubFarmerInGameWithChat() {
        Farmer farmer = Farmer.builder().game(Game.builder().showChat(true).build()).build();
        when(farmerRepository.findByGameIdAndUserId(1L, 1L)).thenReturn(Optional.of(farmer));
    }

    private Instant postAndCaptureCooldown(String content) throws Exception {
        Instant before = Instant.now();
        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, content).with(csrf()))
            .andExpect(status().isOk());
        Instant after = Instant.now();

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(1)).save(saved.capture());
        Instant cooldownUntil = saved.getValue().getChatCooldownUntil();
        assertFalse(cooldownUntil.isBefore(before.plus(ChatMessageController.BANNED_WORD_COOLDOWN)));
        assertFalse(cooldownUntil.isAfter(after.plus(ChatMessageController.BANNED_WORD_COOLDOWN)));
        return cooldownUntil;
    }

    @Test
    public void bannedWordCooldownIsFiveMinutes() {
        assertEquals(java.time.Duration.ofMinutes(5), ChatMessageController.BANNED_WORD_COOLDOWN);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void messageWithBannedWordPutsUserOnCooldownAndIsStillPosted() throws Exception {
        User u = User.builder().id(1L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubFarmerInGameWithChat();
        stubBannedWords("heck", "darn");

        postAndCaptureCooldown("well DARN it!");

        ArgumentCaptor<ChatMessage> message = ArgumentCaptor.forClass(ChatMessage.class);
        verify(chatMessageRepository, times(1)).save(message.capture());
        assertEquals("well **** it!", message.getValue().getMessage());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void messageWithBannedWordReturnsBannedWordAndCooldownSeconds() throws Exception {
        User u = User.builder().id(1L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubFarmerInGameWithChat();
        stubBannedWords("heck", "darn");

        MvcResult response = mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "well DARN it!").with(csrf()))
            .andExpect(status().isOk()).andReturn();

        Map<String, Object> json = responseToJson(response);
        assertEquals("darn", json.get("bannedWord"));
        assertEquals(300, json.get("cooldownSeconds"));
        // The chat message fields are still at the top level of the response
        assertEquals("well **** it!", json.get("message"));
        assertEquals(1, json.get("gameId"));
        assertEquals(1, json.get("userId"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void messageWithoutBannedWordDoesNotReturnCooldownFields() throws Exception {
        User u = User.builder().id(1L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubFarmerInGameWithChat();
        stubBannedWords("darn");

        MvcResult response = mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "hello").with(csrf()))
            .andExpect(status().isOk()).andReturn();

        Map<String, Object> json = responseToJson(response);
        assertFalse(json.containsKey("bannedWord"));
        assertFalse(json.containsKey("cooldownSeconds"));
        assertEquals("hello", json.get("message"));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void bannedWordCooldownReplacesExpiredCooldown() throws Exception {
        User u = User.builder().id(1L).chatCooldownUntil(Instant.now().minusSeconds(10)).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubFarmerInGameWithChat();
        stubBannedWords("darn");

        postAndCaptureCooldown("darn");
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void bannedWordFallsBackToCurrentUserWhenNotInRepository() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        stubFarmerInGameWithChat();
        stubBannedWords("darn");

        postAndCaptureCooldown("darn");
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminSendingBannedWordIsAlsoPutOnCooldown() throws Exception {
        User u = User.builder().id(1L).admin(true).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubBannedWords("darn");

        postAndCaptureCooldown("darn");
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void messageWithoutBannedWordDoesNotSetCooldown() throws Exception {
        User u = User.builder().id(1L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubFarmerInGameWithChat();
        stubBannedWords("darn");

        // "darned" contains the banned word only as part of a longer word
        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "a darned good cow").with(csrf()))
            .andExpect(status().isOk());

        verify(userRepository, never()).save(any(User.class));
        verify(chatMessageRepository, times(1)).save(any(ChatMessage.class));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userOnLongerCooldownSendingBannedWordKeepsExistingCooldown() throws Exception {
        Instant existing = Instant.now().plusSeconds(3600);
        User u = User.builder().id(1L).chatCooldownUntil(existing).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubFarmerInGameWithChat();
        stubBannedWords("darn");

        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "darn").with(csrf()))
            .andExpect(status().isForbidden());

        verify(userRepository, never()).save(any(User.class));
        verify(chatMessageRepository, never()).save(any(ChatMessage.class));
        assertEquals(existing, u.getChatCooldownUntil());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userNotInGameSendingBannedWordIsNotPutOnCooldown() throws Exception {
        User u = User.builder().id(1L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(farmerRepository.findByGameIdAndUserId(1L, 1L)).thenReturn(Optional.empty());
        stubBannedWords("darn");

        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, "darn").with(csrf()))
            .andExpect(status().isForbidden());

        verify(userRepository, never()).save(any(User.class));
    }

    // A message is censored exactly when its sender is put on a cooldown (issue #412)
    @WithMockUser(roles = {"USER"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        # banned word | message                     | posted as                   | cooldown
        darn          | darn it                     | **** it                     | true
        darn          | darn_it                     | darn_it                     | false
        éclair        | ÉCLAIR                      | ******                      | true
        darn          | darné                       | darné                       | false
        silly goose   | what a silly   goose        | what a *****   *****        | true
        ass           | class assignment            | class assignment            | false
        """)
    public void messageIsCensoredExactlyWhenSenderIsPutOnCooldown(
            String bannedWord, String content, String postedAs, boolean cooldown) throws Exception {
        User u = User.builder().id(1L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        stubFarmerInGameWithChat();
        stubBannedWords(bannedWord);

        MvcResult response = mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", 1L, content).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        ArgumentCaptor<ChatMessage> message = ArgumentCaptor.forClass(ChatMessage.class);
        verify(chatMessageRepository, times(1)).save(message.capture());
        assertEquals(postedAs, message.getValue().getMessage());

        assertEquals(cooldown, u.getChatCooldownUntil() != null);
        verify(userRepository, times(cooldown ? 1 : 0)).save(u);
        assertEquals(cooldown, responseToJson(response).containsKey("bannedWord"));
    }

    //* */ hide tests
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCannotHideChatMessagesThatDontExist() throws Exception {
        
        // arrange
        Long messageId = 0L;

        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.empty());

        //act 
        mockMvc.perform(put("/api/chat/hide?chatMessageId={messageId}", messageId).with(csrf()))
            .andExpect(status().isNotFound()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findById(messageId);
        verify(chatMessageRepository, times(0)).save(any(ChatMessage.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanHideChatMessages() throws Exception {
        
        // arrange
        Long messageId = 0L;
        Long gameId = 1L;
        Long userId = 1L;

        ChatMessage chatMessage = ChatMessage.builder().id(messageId).userId(1L).gameId(1L).build();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(chatMessage));

        Farmer farmer = Farmer.builder()
            .game(Game.builder().build())
            .build();
when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        //act 
        MvcResult response = mockMvc.perform(put("/api/chat/hide?chatMessageId={messageId}", messageId).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findById(messageId);
        verify(chatMessageRepository, atLeastOnce()).save(any(ChatMessage.class));
        String responseString = response.getResponse().getContentAsString();
        chatMessage.setHidden(true);
        String expectedResponseString = mapper.writeValueAsString(chatMessage);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    // Users can hide messages that are their own
    @WithMockUser(roles = {"USER"})
    @Test
    public void userCanDeleteTheirOwnChatMessages() throws Exception {
        
        // arrange
        Long messageId = 0L;
        Long gameId = 1L;
        Long userId = 1L;

        ChatMessage chatMessage = ChatMessage.builder().id(messageId).userId(1L).gameId(1L).build();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(chatMessage));

        Farmer farmer = Farmer.builder()
                .game(Game.builder().showChat(true).build())
                .build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        //act 
        MvcResult response = mockMvc.perform(put("/api/chat/hide?chatMessageId={messageId}", messageId).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findById(messageId);
        verify(chatMessageRepository, atLeastOnce()).save(any(ChatMessage.class));
        String responseString = response.getResponse().getContentAsString();
        chatMessage.setHidden(true);
        String expectedResponseString = mapper.writeValueAsString(chatMessage);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    // Users cannot hide messages that aren't their own
    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotDeleteOtherUsersChatMessages() throws Exception {
        
        // arrange
        Long messageId = 0L;

        ChatMessage chatMessage = ChatMessage.builder().id(messageId).userId(2L).build();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(chatMessage));

        //act 
        mockMvc.perform(put("/api/chat/hide?chatMessageId={messageId}", messageId).with(csrf()))
            .andExpect(status().isForbidden()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findById(messageId);
        verify(chatMessageRepository, times(0)).save(any(ChatMessage.class));
    }

    // Users cannot hide messages that aren't their own
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanDeleteOtherUsersChatMessages() throws Exception {
        
        // arrange
        Long messageId = 0L;
        Long gameId = 1L;
        Long userId = 1L;

        ChatMessage chatMessage = ChatMessage.builder().id(messageId).userId(2L).gameId(1L).build();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(chatMessage));

        Farmer farmer = Farmer.builder()
                .game(Game.builder().build())
                .build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        //act 
        MvcResult response = mockMvc.perform(put("/api/chat/hide?chatMessageId={messageId}", messageId).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findById(messageId);
        verify(chatMessageRepository, atLeastOnce()).save(any(ChatMessage.class));
        String responseString = response.getResponse().getContentAsString();
        chatMessage.setHidden(true);
        String expectedResponseString = mapper.writeValueAsString(chatMessage);
        log.info("Got back from API: {}",responseString);
        assertEquals(expectedResponseString, responseString);
    }

    
    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotInteractWithChatIfShowChatIsFalse() throws Exception {
        
        // arrange
        Long messageId = 0L;
        Long gameId = 1L;
        Long userId = 1L;
        int page = 0;
        int size = 10;
        String content = "Hello world!";

        ChatMessage chatMessage = ChatMessage.builder().id(messageId).userId(1L).gameId(1L).build();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(chatMessage));

        Farmer farmer = Farmer.builder()
                .game(Game.builder().showChat(false).build())
                .build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        //act 
        mockMvc.perform(put("/api/chat/hide?chatMessageId={messageId}", messageId).with(csrf()))
            .andExpect(status().isForbidden()).andReturn();
        mockMvc.perform(get("/api/chat/get?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isForbidden()).andReturn();
        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", gameId, content).with(csrf()))
            .andExpect(status().isForbidden()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findById(messageId);
        verify(chatMessageRepository, times(0)).save(any(ChatMessage.class));
    }
    
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanInteractWithChatIfShowChatIsFalse() throws Exception {
        
        // arrange
        Long messageId = 0L;
        Long gameId = 1L;
        Long userId = 1L;
        int page = 0;
        int size = 10;
        String content = "Hello world!";

        ChatMessage chatMessage = ChatMessage.builder().id(messageId).userId(1L).gameId(1L).build();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(chatMessage));
        when(chatMessageRepository.findByGameId(gameId, PageRequest.of(page, size, Sort.by("timestamp").descending())))
            .thenReturn(new PageImpl<ChatMessage>(Arrays.asList(chatMessage)));

        Farmer farmer = Farmer.builder()
                .game(Game.builder().showChat(false).build())
                .build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        //act 
        mockMvc.perform(put("/api/chat/hide?chatMessageId={messageId}", messageId).with(csrf()))
            .andExpect(status().isOk()).andReturn();
        mockMvc.perform(get("/api/chat/get?gameId={gameId}&page={page}&size={size}", gameId, page, size))
            .andExpect(status().isOk()).andReturn();
        mockMvc.perform(post("/api/chat/post?gameId={gameId}&content={content}", gameId, content).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(chatMessageRepository, atLeastOnce()).findById(messageId);
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void ownerCanManageAndUseChatWithoutJoiningGame() throws Exception {
        Game game = Game.builder().id(42L).showChat(false).build();
        ChatMessage message = ChatMessage.builder().id(7L).gameId(42L).userId(2L).build();
        PageRequest page = PageRequest.of(0, 10, Sort.by("timestamp").descending());
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameAccessService.canManageGame(any(), eq(game))).thenReturn(true);
        when(chatMessageRepository.findById(Long.valueOf(7L))).thenReturn(Optional.of(message));
        when(chatMessageRepository.findByGameId(42L, page)).thenReturn(Page.empty());
        when(chatMessageRepository.findAllByGameId(42L, page)).thenReturn(Page.empty());
        when(chatMessageRepository.findByGameIdAndHidden(42L, page)).thenReturn(Page.empty());

        mockMvc.perform(get("/api/chat/get?gameId=42&page=0&size=10")).andExpect(status().isOk());
        mockMvc.perform(post("/api/chat/post?gameId=42&content=hello").with(csrf())).andExpect(status().isOk());
        mockMvc.perform(get("/api/chat/admin/get?gameId=42&page=0&size=10")).andExpect(status().isOk());
        mockMvc.perform(get("/api/chat/admin/hidden?gameId=42&page=0&size=10")).andExpect(status().isOk());
        mockMvc.perform(put("/api/chat/hide?chatMessageId=7").with(csrf())).andExpect(status().isOk());
        verify(gameAccessService, times(2)).checkCanManageGame(any(), eq(42L));
        assertEquals(true, message.isHidden());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userWithoutInstructorRoleCannotManageChat() throws Exception {
        Game game = Game.builder().id(42L).showChat(false).build();
        PageRequest page = PageRequest.of(0, 10, Sort.by("timestamp").descending());
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameAccessService.canManageGame(any(), eq(game))).thenReturn(true);
        when(chatMessageRepository.findByGameId(42L, page)).thenReturn(Page.empty());

        mockMvc.perform(get("/api/chat/get?gameId=42&page=0&size=10")).andExpect(status().isForbidden());

        verify(gameRepository, never()).findById(42L);
        verify(gameAccessService, never()).canManageGame(any(), any());
        verify(chatMessageRepository, never()).findByGameId(42L, page);
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void nonOwnerHasOnlyPlayerChatRights() throws Exception {
        Game game = Game.builder().id(42L).showChat(true).build();
        ChatMessage otherMessage = ChatMessage.builder().id(7L).gameId(42L).userId(2L).build();
        ChatMessage ownMessage = ChatMessage.builder().id(8L).gameId(42L).userId(1L).build();
        PageRequest page = PageRequest.of(0, 10, Sort.by("timestamp").descending());
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(chatMessageRepository.findById(Long.valueOf(7L))).thenReturn(Optional.of(otherMessage));
        when(chatMessageRepository.findById(Long.valueOf(8L))).thenReturn(Optional.of(ownMessage));
        when(chatMessageRepository.findByGameId(42L, page)).thenReturn(Page.empty());
        doThrow(new GameManagementDeniedException(42L)).when(gameAccessService).checkCanManageGame(any(), eq(42L));

        mockMvc.perform(get("/api/chat/admin/get?gameId=42&page=0&size=10")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/admin/hidden?gameId=42&page=0&size=10")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/get?gameId=42&page=0&size=10")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/chat/hide?chatMessageId=7").with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/chat/hide?chatMessageId=8").with(csrf())).andExpect(status().isForbidden());
        verify(chatMessageRepository, never()).save(any());

        when(farmerRepository.findByGameIdAndUserId(42L, 1L))
            .thenReturn(Optional.of(Farmer.builder().game(game).build()));
        mockMvc.perform(get("/api/chat/get?gameId=42&page=0&size=10")).andExpect(status().isOk());
        mockMvc.perform(put("/api/chat/hide?chatMessageId=8").with(csrf())).andExpect(status().isOk());
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanHideWithoutFarmerRecord() throws Exception {
        ChatMessage message = ChatMessage.builder().id(7L).gameId(42L).userId(2L).build();
        when(chatMessageRepository.findById(Long.valueOf(7L))).thenReturn(Optional.of(message));
        mockMvc.perform(put("/api/chat/hide?chatMessageId=7").with(csrf())).andExpect(status().isOk());
        verify(chatMessageRepository).save(message);
    }
}