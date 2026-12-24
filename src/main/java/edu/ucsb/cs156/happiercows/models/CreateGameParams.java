package edu.ucsb.cs156.happiercows.models;

import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.NumberFormat;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
public class CreateGameParams {
    private String name;
    @NumberFormat
    private double cowPrice;
    @NumberFormat
    private double purchaseFee;
    @NumberFormat
    private double sellingFee;
    @NumberFormat
    private double milkPrice;
    @NumberFormat
    private double startingBalance;
    @DateTimeFormat
    private LocalDateTime startingDate;
    @DateTimeFormat
    private LocalDateTime lastDate;
    @Builder.Default
    private Boolean showLeaderboard = false;
    @Builder.Default
    private Boolean showChat = false;
    @NumberFormat
    private int capacityPerUser;
    @NumberFormat
    private int carryingCapacity;
    @NumberFormat
    private double degradationRate;

    private String aboveCapacityHealthUpdateStrategy;
    private String belowCapacityHealthUpdateStrategy;

    private boolean hidden;

    // Optional id of the Course this game is associated with; null means no course.
    private Long courseId;

    // Optional id of the consent briefing attached to this game.
    private Long consentBriefingId;

    // Optional id of the owner of the game (#499). Only an admin may choose
    // somebody else; null means whoever creates the game.
    private Long ownerId;
}
