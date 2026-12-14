package edu.ucsb.cs156.happiercows.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;

@Data
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@Entity(name = "farmer")
public class Farmer {
    @EmbeddedId
    @JsonIgnore
    @Builder.Default
    private FarmerKey id = new FarmerKey();

    @MapsId("userId")
    @ManyToOne
    @JsonIgnore
    private User user;

    @MapsId("gameId")
    @ManyToOne
    @JsonIgnore
    private Game game;

    private String username;

    private double totalWealth;

    private int numOfCows;

    private double cowHealth;

    private int cowsBought;

    private int cowsSold;

    private int cowDeaths;

    // The number given to this farmer's most recent herd (3 for "Herd #3").
    // The next herd they buy gets this plus one, so a number is never used
    // twice, even after the herd that had it has been sold or has died. It is
    // 0 for a farmer who has never had a herd.
    @JsonIgnore
    private int lastHerdNumber;

    // userID and gameId are used by the frontend
    @JsonInclude
    public long getUserId() {
      return user.getId();
    }

    @JsonInclude
    public long getGameId() {
        return game.getId();
    }

    public void setId(FarmerKey id) {
        this.id = id;
    }
    
    public FarmerKey getId() {
        return this.id;
    }
}
