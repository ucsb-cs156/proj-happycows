package edu.ucsb.cs156.happiercows.jobs;


import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.User;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Herd;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.HerdRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.FarmLock;
import edu.ucsb.cs156.jobs.services.JobContext;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Optional;

@AllArgsConstructor
public class SetCowHealthJob implements SingleGameJob {

    // The cow health of a farmer who has no cows.
    public static final double EMPTY_FARM_HEALTH = 100.0;

    private long gameID;
    private double newCowHealth;

    @Getter
    private GameRepository gameRepository;
    @Getter
    private FarmerRepository farmerRepository;
    @Getter
    private UserRepository userRepository;
    @Getter
    private HerdRepository herdRepository;
    // Each farm is changed in a transaction of its own; see FarmLock.
    @Getter
    private FarmLock farmLock;

    @Override
    public Long getScopeId() {
        return gameID;
    }

    @Override
    public void accept(JobContext ctx) throws Exception {
        ctx.log("Setting cow health...");

        Optional<Game> game = gameRepository.findById(gameID);


        if (game.isPresent()) {
            if (!GameGate.shouldProcess(game.get(), gameRepository, ctx)) {
                return;
            }
            ctx.log("Game " + game.get().getName());

            Iterable<Farmer> allFarmer = farmerRepository.findByGameId(game.get().getId());

            // The farmers were listed a moment ago, and may have bought or
            // sold cows since. Each one is read again, locked, and changed in
            // a transaction of its own, so that their purchase or sale is kept.
            for (Farmer listedFarmer : allFarmer) {
                farmLock.withLockedFarmer(listedFarmer, farmer -> {
                    User user = farmer.getUser();
                    ctx.log("User: " + user.getFullName() + ", numCows: " + farmer.getNumOfCows() + ", cowHealth: " + farmer.getCowHealth());

                    boolean hasHerds = false;
                    for (Herd herd : herdRepository.findByGameIdAndUserId(game.get().getId(), farmer.getUserId())) {
                        hasHerds = true;
                        ctx.log(" Herd #" + herd.getHerdNumber() + ": old health: " + herd.getHealth() + ", new health: " + newCowHealth);
                        herd.setHealth(newCowHealth);
                        herdRepository.save(herd);
                    }

                    // The farmer's cow health is the average over their herds, so
                    // it is the new health when they have any. A farmer with no
                    // cows stays at 100 (the health a newly bought herd starts
                    // at), as in UpdateCowHealthJob and when buying and selling.
                    double newFarmerHealth = hasHerds ? newCowHealth : EMPTY_FARM_HEALTH;
                    ctx.log(" old cow health: " + farmer.getCowHealth() + ", new cow health: " + newFarmerHealth);
                    farmer.setCowHealth(newFarmerHealth);
                    farmerRepository.save(farmer);
                });
            }

            ctx.log("Cow health has been set!");
        } else {
            ctx.log(String.format("No game found for id %d", gameID));
        }

    }
}
