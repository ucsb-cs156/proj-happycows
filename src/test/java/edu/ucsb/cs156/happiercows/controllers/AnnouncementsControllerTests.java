package edu.ucsb.cs156.happiercows.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.eq;

import static org.mockito.ArgumentMatchers.any;

import org.mockito.ArgumentCaptor;

import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.util.TimeZone;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import edu.ucsb.cs156.happiercows.ControllerTestCase;
import edu.ucsb.cs156.happiercows.repositories.AnnouncementRepository;
import edu.ucsb.cs156.happiercows.entities.Announcement;

import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import edu.ucsb.cs156.happiercows.errors.GameManagementDeniedException;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@WebMvcTest(controllers = AnnouncementsController.class)
public class AnnouncementsControllerTests extends ControllerTestCase {
    private static final ZoneId ANNOUNCEMENTS_TIME_ZONE = ZoneId.of("America/Los_Angeles");

    @MockBean
    AnnouncementRepository announcementRepository;

    @MockBean
    FarmerRepository farmerRepository;

    @MockBean
    UserRepository userRepository;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    GameAccessService gameAccessService;

    @Autowired
    ObjectMapper mapper;


    private Date asDate(LocalDateTime localDateTime) {
        return Date.from(localDateTime.atZone(ANNOUNCEMENTS_TIME_ZONE).toInstant());
    }
    //* */ post tests
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanPostAnnouncements() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        Long userId = 1L;
        String announcement = "Hello world!";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");
        LocalDateTime end = LocalDateTime.parse("2025-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).endDate(asDate(end)).announcementText(announcement).build();

        when(announcementRepository.save(any(Announcement.class))).thenReturn(announcementObj);

        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.empty());

        // act
        MvcResult response = mockMvc.perform(post("/api/announcements/post?gameId={gameId}&startDate={start}&endDate={end}&announcementText={announcement}", gameId, start, end, announcement).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).save(any(Announcement.class));
        String announcementString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementObj);
        log.info("Got back from API: {}", announcementString);
        assertEquals(expectedResponseString, announcementString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userInGameCanPostAnnouncements() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        Long userId = 1L;
        String announcement = "Hello world!";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText(announcement).build();

        when(announcementRepository.save(any(Announcement.class))).thenReturn(announcementObj);

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        MvcResult response = mockMvc.perform(post("/api/announcements/post?gameId={gameId}&startDate={start}&announcementText={announcement}", gameId, start, announcement).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).save(any(Announcement.class));
        String announcementString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementObj);
        log.info("Got back from API: {}", announcementString);
        assertEquals(expectedResponseString, announcementString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCanPostAnnouncementWithoutStartAndEndTime() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        Long userId = 1L;
        String announcement = "Hello world!";

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).announcementText(announcement).build();

        when(announcementRepository.save(any(Announcement.class))).thenReturn(announcementObj);

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        mockMvc.perform(post("/api/announcements/post?gameId={gameId}&announcementText={announcement}", gameId, announcement).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        ArgumentCaptor<Announcement> captor = ArgumentCaptor.forClass(Announcement.class);
        verify(announcementRepository, atLeastOnce()).save(captor.capture());

        // The default startDate must be computed in Pacific time before
        // being converted to an absolute instant, not in whatever the JVM's
        // own default timezone happens to be (issue #318) - otherwise
        // "now, labeled as Pacific" and "now, computed in the JVM's zone
        // but mislabeled as Pacific" would produce different instants
        // whenever those two zones disagree (e.g. a UTC-zoned CI runner).
        long millisFromNow = Math.abs(
                captor.getValue().getStartDate().getTime() - System.currentTimeMillis());
        assertTrue(millisFromNow < 10_000);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotPostAnnouncementWithEmptyString() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        Long userId = 1L;
        String announcement = "";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText(announcement).build();

        when(announcementRepository.save(any(Announcement.class))).thenReturn(announcementObj);

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        mockMvc.perform(post("/api/announcements/post?gameId={gameId}&startDate={start}&announcementText={announcement}", gameId, start, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCannotPostAnnouncementThatIsTooLong() throws Exception {

        // arrange
        Long gameId = 1L;
        String announcement = "a".repeat(256);
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        //act
        mockMvc.perform(post("/api/announcements/post?gameId={gameId}&startDate={start}&announcementText={announcement}", gameId, start, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanPostAnnouncementAtMaxLength() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        String announcement = "a".repeat(255);
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText(announcement).build();
        when(announcementRepository.save(any(Announcement.class))).thenReturn(announcementObj);

        //act
        mockMvc.perform(post("/api/announcements/post?gameId={gameId}&startDate={start}&announcementText={announcement}", gameId, start, announcement).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotPostAnnouncementWithEndBeforeStart() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        Long userId = 1L;
        String announcement = "Announcement";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");
        LocalDateTime end = LocalDateTime.parse("2022-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).endDate(asDate(end)).announcementText(announcement).build();

        when(announcementRepository.save(any(Announcement.class))).thenReturn(announcementObj);

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        mockMvc.perform(post("/api/announcements/post?gameId={gameId}&startDate={start}&endDate={end}&announcementText={announcement}", gameId, start, end, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userNotInGameCannotPostAnnouncements() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        Long userId = 1L;
        String announcement = "Hello world!";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText(announcement).build();

        when(announcementRepository.save(any(Announcement.class))).thenReturn(announcementObj);

        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.empty());

        // act
        mockMvc.perform(post("/api/announcements/post?gameId={gameId}&startDate={start}&announcementText={announcement}", gameId, start, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    //* */ delete tests
    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCannotDeleteAnnouncementsThatDontExist() throws Exception {

        // arrange
        Long id = 0L;

        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.empty());

        // act
        mockMvc.perform(delete("/api/announcements/delete?id={id}", id).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        verify(announcementRepository, times(0)).delete(any(Announcement.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanDeleteAnnouncements() throws Exception {

        // arrange
        Long gameId = 1L;
        Long id = 0L;
        String announcement = "Hello world!";
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT-8:00"));
        Date start = sdf.parse("2024-03-03T17:39:43.000-08:00");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(start).announcementText(announcement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        // act
        MvcResult response = mockMvc.perform(delete("/api/announcements/delete?id={id}", id).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        verify(announcementRepository, atLeastOnce()).delete(any(Announcement.class));
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementObj);
        log.info("Got back from API: {}", responseString);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCanGetAllAnnouncements() throws Exception {

        // arrange
        Long id1 = 0L;
        Long id2 = 1L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement1 = "Hello world!";
        String announcement2 = "Hello world2!";
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT-8:00"));
        Date start = sdf.parse("2024-03-03T17:39:43.000-08:00");

        Announcement announcementObj1 = Announcement.builder().id(id1).gameId(gameId).startDate(start).announcementText(announcement1).build();
        Announcement announcementObj2 = Announcement.builder().id(id2).gameId(gameId).startDate(start).announcementText(announcement2).build();
        List<Announcement> announcementList = new ArrayList<>();
        announcementList.add(announcementObj1);
        announcementList.add(announcementObj2);
        Pageable pageable = PageRequest.of(0, 1000, Sort.by("startDate").descending());
        Page<Announcement> announcementPage = new PageImpl<Announcement>(announcementList, pageable, 2);

        when(announcementRepository.findByGameId(gameId, pageable)).thenReturn(announcementPage);

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        MvcResult response = mockMvc.perform(get("/api/announcements/getbygameid?gameId={gameId}", gameId))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByGameId(gameId, pageable);
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementPage);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotGetAllAnnouncementsIfNotInGame() throws Exception {

        // arrange
        Long id1 = 0L;
        Long id2 = 1L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement1 = "Hello world!";
        String announcement2 = "Hello world2!";
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT-8:00"));
        Date start = sdf.parse("2024-03-03T17:39:43.000-08:00");

        Announcement announcementObj1 = Announcement.builder().id(id1).gameId(gameId).startDate(start).announcementText(announcement1).build();
        Announcement announcementObj2 = Announcement.builder().id(id2).gameId(gameId).startDate(start).announcementText(announcement2).build();
        List<Announcement> announcementList = new ArrayList<>();
        announcementList.add(announcementObj1);
        announcementList.add(announcementObj2);
        Pageable pageable = PageRequest.of(0, 1000, Sort.by("startDate").descending());
        Page<Announcement> announcementPage = new PageImpl<Announcement>(announcementList, pageable, 2);

        when(announcementRepository.findByGameId(gameId, pageable)).thenReturn(announcementPage);

        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.empty());

        // act
        mockMvc.perform(get("/api/announcements/getbygameid?gameId={gameId}", gameId))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).findByGameId(gameId, pageable);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanGetAllAnnouncements() throws Exception {

        // arrange
        Long id1 = 0L;
        Long id2 = 1L;
        Long gameId = 1L;
        String announcement1 = "Hello world!";
        String announcement2 = "Hello world2!";
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT-8:00"));
        Date start = sdf.parse("2024-03-03T17:39:43.000-08:00");

        Announcement announcementObj1 = Announcement.builder().id(id1).gameId(gameId).startDate(start).announcementText(announcement1).build();
        Announcement announcementObj2 = Announcement.builder().id(id2).gameId(gameId).startDate(start).announcementText(announcement2).build();
        List<Announcement> announcementList = new ArrayList<>();
        announcementList.add(announcementObj1);
        announcementList.add(announcementObj2);
        Pageable pageable = PageRequest.of(0, 1000, Sort.by("startDate").descending());
        Page<Announcement> announcementPage = new PageImpl<Announcement>(announcementList, pageable, 2);

        when(announcementRepository.findByGameId(gameId, pageable)).thenReturn(announcementPage);

        // act
        MvcResult response = mockMvc.perform(get("/api/announcements/getbygameid?gameId={gameId}", gameId))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByGameId(gameId, pageable);
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementPage);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCanGetCurrentAnnouncementsIfInGame() throws Exception {

        // arrange
        Long id1 = 0L;
        Long id2 = 1L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement1 = "Current announcement 1";
        String announcement2 = "Current announcement 2";

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT-8:00"));
        Date start = sdf.parse("2024-03-03T17:39:43.000-08:00");

        Announcement announcementObj1 = Announcement.builder()
            .id(id1)
            .gameId(gameId)
            .startDate(start)
            .announcementText(announcement1)
            .build();

        Announcement announcementObj2 = Announcement.builder()
            .id(id2)
            .gameId(gameId)
            .startDate(start)
            .announcementText(announcement2)
            .build();

        List<Announcement> announcementList = new ArrayList<>();
        announcementList.add(announcementObj1);
        announcementList.add(announcementObj2);

        Pageable pageable = PageRequest.of(0, 1000, Sort.by("startDate").descending());
        Page<Announcement> announcementPage = new PageImpl<Announcement>(announcementList, pageable, 2);

        when(announcementRepository.findCurrentByGameId(gameId, pageable)).thenReturn(announcementPage);

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        MvcResult response = mockMvc.perform(get("/api/announcements/current?gameId={gameId}", gameId))
            .andExpect(status().isOk())
            .andReturn();

        // assert
        verify(farmerRepository, atLeastOnce()).findByGameIdAndUserId(gameId, userId);
        verify(announcementRepository, atLeastOnce()).findCurrentByGameId(gameId, pageable);

        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementList);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotGetCurrentAnnouncementsIfNotInGame() throws Exception {

        // arrange
        Long gameId = 1L;
        Long userId = 1L;

        Pageable pageable = PageRequest.of(0, 1000, Sort.by("startDate").descending());

        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.empty());

        // act
        MvcResult response = mockMvc.perform(get("/api/announcements/current?gameId={gameId}", gameId))
            .andExpect(status().isForbidden())
            .andReturn();

        // assert
        verify(farmerRepository, atLeastOnce()).findByGameIdAndUserId(gameId, userId);
        verify(announcementRepository, times(0)).findCurrentByGameId(gameId, pageable);

        String responseString = response.getResponse().getContentAsString();
        assertEquals("User is not a member of this game.", responseString);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanGetCurrentAnnouncements() throws Exception {

        // arrange
        Long id1 = 0L;
        Long id2 = 1L;
        Long gameId = 1L;
        String announcement1 = "Current announcement 1";
        String announcement2 = "Current announcement 2";

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT-8:00"));
        Date start = sdf.parse("2024-03-03T17:39:43.000-08:00");

        Announcement announcementObj1 = Announcement.builder()
            .id(id1)
            .gameId(gameId)
            .startDate(start)
            .announcementText(announcement1)
            .build();

        Announcement announcementObj2 = Announcement.builder()
            .id(id2)
            .gameId(gameId)
            .startDate(start)
            .announcementText(announcement2)
            .build();

        List<Announcement> announcementList = new ArrayList<>();
        announcementList.add(announcementObj1);
        announcementList.add(announcementObj2);

        Pageable pageable = PageRequest.of(0, 1000, Sort.by("startDate").descending());
        Page<Announcement> announcementPage = new PageImpl<Announcement>(announcementList, pageable, 2);

        when(announcementRepository.findCurrentByGameId(gameId, pageable)).thenReturn(announcementPage);

        // act
        MvcResult response = mockMvc.perform(get("/api/announcements/current?gameId={gameId}", gameId))
            .andExpect(status().isOk())
            .andReturn();

        // assert
        verify(farmerRepository, times(0)).findByGameIdAndUserId(any(), any());
        verify(announcementRepository, atLeastOnce()).findCurrentByGameId(gameId, pageable);

        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementList);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCanGetAnnouncementById() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        String announcement = "Hello world!";
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
        sdf.setTimeZone(TimeZone.getTimeZone("GMT-8:00"));
        Date start = sdf.parse("2024-03-03T17:39:43.000-08:00");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(start).announcementText(announcement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        // act
        MvcResult response = mockMvc.perform(get("/api/announcements/getbyid?id={id}", id))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementObj);
        assertEquals(expectedResponseString, responseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotGetAnnouncementByIdThatDoesNotExist() throws Exception {
        Long id = 0L;

        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.empty());

        // act
        mockMvc.perform(get("/api/announcements/getbyid?id={id}", id))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanEditAnnouncement() throws Exception {

        Long id = 0L;
        Long gameId = 1L;
        String announcement = "Hello world!";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText(announcement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        // act
        MvcResult response = mockMvc.perform(get("/api/announcements/getbyid?id={id}", id))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementObj);
        assertEquals(expectedResponseString, responseString);

        // arrange
        String editedAnnouncement = "Hello world edited!";
        LocalDateTime editedStart = LocalDateTime.parse("2023-03-03T17:39:43");
        LocalDateTime editedEnd = LocalDateTime.parse("2025-03-03T17:39:43");

        Announcement editedAnnouncementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(editedStart)).endDate(asDate(editedEnd)).announcementText(editedAnnouncement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        // act
        MvcResult editedResponse = mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&startDate={start}&endDate={end}&announcementText={announcement}", id, gameId, editedStart, editedEnd, editedAnnouncement).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        verify(announcementRepository, atLeastOnce()).save(any(Announcement.class));
        String editedResponseString = editedResponse.getResponse().getContentAsString();
        String editedExpectedResponseString = mapper.writeValueAsString(editedAnnouncementObj);
        assertEquals(editedExpectedResponseString, editedResponseString);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCanEditAnnouncementWithoutStart() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement = "Hello world!";

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).announcementText(announcement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        MvcResult response = mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&announcementText={announcement}", id, gameId, announcement).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        ArgumentCaptor<Announcement> captor = ArgumentCaptor.forClass(Announcement.class);
        verify(announcementRepository, atLeastOnce()).save(captor.capture());
        String responseString = response.getResponse().getContentAsString();
        String expectedResponseString = mapper.writeValueAsString(announcementObj);
        assertEquals(expectedResponseString, responseString);

        // Same reasoning as userCanPostAnnouncementWithoutStartAndEndTime:
        // the default startDate must be computed in Pacific time, not
        // whatever the JVM's own default timezone happens to be (#318).
        long millisFromNow = Math.abs(
                captor.getValue().getStartDate().getTime() - System.currentTimeMillis());
        assertTrue(millisFromNow < 10_000);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotEditAnnouncementIfNotInGame() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement = "Hello world!";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText(announcement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.empty());

        // act
        mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&startDate={start}&announcementText={announcement}", id, gameId, start, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotEditAnnouncementThatDoesNotExist() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement = "Hello world!";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.empty());

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&startDate={start}&announcementText={announcement}", id, gameId, start, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).findByAnnouncementId(id);
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotEditAnnouncementToHaveEmptyStringAsAnnouncement() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement = "";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText(announcement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&startDate={start}&announcementText={announcement}", id, gameId, start, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).findByAnnouncementId(id);
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userCannotEditAnnouncementToHaveEndBeforeStart() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        Long userId = 1L;
        String announcement = "Announcement";
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");
        LocalDateTime end = LocalDateTime.parse("2022-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).endDate(asDate(end)).announcementText(announcement).build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        Farmer farmer = Farmer.builder().build();
        when(farmerRepository.findByGameIdAndUserId(gameId, userId)).thenReturn(Optional.of(farmer));

        // act
        mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&startDate={start}&endDate={end}&announcementText={announcement}", id, gameId, start, end, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).findByAnnouncementId(id);
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCannotEditAnnouncementThatIsTooLong() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        String announcement = "a".repeat(256);
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText("short").build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        //act
        mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&startDate={start}&announcementText={announcement}", id, gameId, start, announcement).with(csrf()))
            .andExpect(status().isBadRequest()).andReturn();

        // assert
        verify(announcementRepository, times(0)).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"ADMIN"})
    @Test
    public void adminCanEditAnnouncementAtMaxLength() throws Exception {

        // arrange
        Long id = 0L;
        Long gameId = 1L;
        String announcement = "a".repeat(255);
        LocalDateTime start = LocalDateTime.parse("2024-03-03T17:39:43");

        Announcement announcementObj = Announcement.builder().id(id).gameId(gameId).startDate(asDate(start)).announcementText("short").build();
        when(announcementRepository.findByAnnouncementId(id)).thenReturn(Optional.of(announcementObj));

        //act
        mockMvc.perform(put("/api/announcements/put?id={id}&gameId={gameId}&startDate={start}&announcementText={announcement}", id, gameId, start, announcement).with(csrf()))
            .andExpect(status().isOk()).andReturn();

        // assert
        verify(announcementRepository, atLeastOnce()).save(any(Announcement.class));
    }

    @WithMockUser(roles = {"INSTRUCTOR"})
    @Test
    public void ownerCanManageAnnouncementsWithoutJoiningGame() throws Exception {
        Game game = Game.builder().id(42L).build();
        Announcement announcement = Announcement.builder().id(7L).gameId(42L).announcementText("old").build();
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameAccessService.canManageGame(any(), eq(game))).thenReturn(true);
        when(announcementRepository.findByAnnouncementId(7L)).thenReturn(Optional.of(announcement));
        when(announcementRepository.findByGameId(eq(42L), any())).thenReturn(Page.empty());
        when(announcementRepository.findCurrentByGameId(eq(42L), any())).thenReturn(Page.empty());

        mockMvc.perform(post("/api/announcements/post?gameId=42&announcementText=new").with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/announcements/getbygameid?gameId=42")).andExpect(status().isOk());
        mockMvc.perform(get("/api/announcements/current?gameId=42")).andExpect(status().isOk());
        mockMvc.perform(put("/api/announcements/put?id=7&gameId=42&announcementText=updated").with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(delete("/api/announcements/delete?id=7").with(csrf())).andExpect(status().isOk());
        verify(gameAccessService).checkCanManageGame(any(), eq(42L));
        verify(announcementRepository).delete(announcement);
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void userWithoutInstructorRoleCannotManageAnnouncements() throws Exception {
        Game game = Game.builder().id(42L).build();
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameAccessService.canManageGame(any(), eq(game))).thenReturn(true);
        when(announcementRepository.findCurrentByGameId(eq(42L), any())).thenReturn(Page.empty());

        mockMvc.perform(get("/api/announcements/current?gameId=42")).andExpect(status().isForbidden());

        verify(gameRepository, never()).findById(42L);
        verify(gameAccessService, never()).canManageGame(any(), any());
        verify(announcementRepository, never()).findCurrentByGameId(any(), any());
    }

    @WithMockUser(roles = {"USER", "INSTRUCTOR"})
    @Test
    public void nonOwnerHasOnlyPlayerAnnouncementRights() throws Exception {
        Game game = Game.builder().id(42L).build();
        Announcement announcement = Announcement.builder().id(7L).gameId(42L).build();
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(announcementRepository.findByAnnouncementId(7L)).thenReturn(Optional.of(announcement));
        doThrow(new GameManagementDeniedException(42L)).when(gameAccessService).checkCanManageGame(any(), eq(42L));

        mockMvc.perform(post("/api/announcements/post?gameId=42&announcementText=new").with(csrf()))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/announcements/current?gameId=42")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/announcements/delete?id=7").with(csrf())).andExpect(status().isForbidden());
        verify(announcementRepository, never()).delete(any());

        when(farmerRepository.findByGameIdAndUserId(42L, 1L)).thenReturn(Optional.of(Farmer.builder().build()));
        mockMvc.perform(post("/api/announcements/post?gameId=42&announcementText=new").with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(put("/api/announcements/put?id=7&gameId=42&announcementText=updated").with(csrf()))
            .andExpect(status().isOk());
    }

    @WithMockUser(roles = {"USER"})
    @Test
    public void editCannotSpoofAnnouncementGame() throws Exception {
        Announcement announcement = Announcement.builder().id(7L).gameId(43L).announcementText("old").build();
        when(announcementRepository.findByAnnouncementId(7L)).thenReturn(Optional.of(announcement));
        when(farmerRepository.findByGameIdAndUserId(42L, 1L)).thenReturn(Optional.of(Farmer.builder().build()));

        mockMvc.perform(put("/api/announcements/put?id=7&gameId=42&announcementText=spoof").with(csrf()))
            .andExpect(status().isBadRequest());
        assertEquals("old", announcement.getAnnouncementText());
        verify(announcementRepository, never()).save(any());
    }
}
