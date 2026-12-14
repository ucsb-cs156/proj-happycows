package edu.ucsb.cs156.happiercows.jobs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import edu.ucsb.cs156.happiercows.JobTestCase;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.HerdRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.FarmLock;

@RestClientTest(SetCowHealthJobFactory.class)

public class SetCowHealthJobFactoryTests extends JobTestCase {

    @MockBean
    FarmLock farmLock;

    @MockBean
    GameRepository gameRepository;

    @MockBean
    FarmerRepository farmerRepository;

    @MockBean
    UserRepository userRepository;

    @MockBean
    HerdRepository herdRepository;

    @Autowired
    SetCowHealthJobFactory setCowHealthJobFactory;

    @Test
    void test_create() throws Exception {

        // Act
        SetCowHealthJob setCowHealthJob = (SetCowHealthJob) setCowHealthJobFactory.create(117L,2.0);

        // Assert
        assertEquals(gameRepository,setCowHealthJob.getGameRepository());
        assertEquals(farmerRepository,setCowHealthJob.getFarmerRepository());
        assertEquals(userRepository,setCowHealthJob.getUserRepository());
        assertEquals(herdRepository,setCowHealthJob.getHerdRepository());
        assertEquals(farmLock,setCowHealthJob.getFarmLock());

    }
}

