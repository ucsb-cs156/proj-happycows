package edu.ucsb.cs156.happiercows.jobs;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.HerdRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.jobs.services.JobContextConsumer;
import edu.ucsb.cs156.happiercows.services.GamePlusBuilderService;
import edu.ucsb.cs156.happiercows.services.FarmLock;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class UpdateCowHealthJobFactory  {

    @Autowired 
    private GameRepository gameRepository;
  
    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GamePlusBuilderService gamePlusBuilderService;

    @Autowired
    private HerdRepository herdRepository;

    @Autowired
    private FarmLock farmLock;

    public JobContextConsumer create() {
        log.info("gameRepository = " + gameRepository);
        log.info("farmerRepository = " + farmerRepository);
        return new UpdateCowHealthJob(gameRepository, farmerRepository, userRepository, gamePlusBuilderService, herdRepository, farmLock, Math::random);
    }
}
