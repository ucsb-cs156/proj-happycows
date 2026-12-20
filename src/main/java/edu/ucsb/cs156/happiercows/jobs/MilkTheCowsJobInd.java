package edu.ucsb.cs156.happiercows.jobs;


import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.repositories.GameRepository;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.UserRepository;
import edu.ucsb.cs156.happiercows.services.FarmLock;
import edu.ucsb.cs156.jobs.services.JobContext;
import lombok.AllArgsConstructor;
import lombok.Getter;
import java.util.Optional;

@AllArgsConstructor
public class MilkTheCowsJobInd implements SingleGameJob {

    @Getter
    private GameRepository gameRepository;
    @Getter
    private FarmerRepository farmerRepository;
    @Getter
    private UserRepository userRepository;
    @Getter
    private ProfitRepository profitRepository;

    @Getter
    private FarmLock farmLock;
    @Getter
    private long gameID;

    public String formatDollars(double amount) {
        return  String.format("$%.2f", amount);
    }

    @Override
    public Long getScopeId() {
        return gameID;
    }

    @Override
    public void accept(JobContext ctx) throws Exception {
        ctx.log("Starting to milk the cows");
        Optional<Game> commonMilkedOpt = gameRepository.findById(gameID);

        if(commonMilkedOpt.isPresent()){
            Game commonMilked = commonMilkedOpt.get();
            if (!GameGate.shouldProcess(commonMilked, gameRepository, ctx)) {
                return;
            }
            String name = commonMilked.getName();
            double milkPrice = commonMilked.getMilkPrice();
            ctx.log("Milking cows for Game: " + name + ", Milk Price: " + formatDollars(milkPrice));

            Iterable<Farmer> allFarmer = farmerRepository.findByGameId(commonMilked.getId());

            // Each farmer is read again, locked, and milked in a transaction of
            // its own; see MilkTheCowsJob.
            for (Farmer listedFarmer : allFarmer) {
                farmLock.withLockedFarmer(listedFarmer,
                        farmer -> MilkTheCowsJob.milkCows(ctx, commonMilked, farmer, profitRepository, farmerRepository));
            }
            

            ctx.log("Cows have been milked!");
        } else {
            ctx.log(String.format("No game found for id %d", gameID));
        }
    }

}
