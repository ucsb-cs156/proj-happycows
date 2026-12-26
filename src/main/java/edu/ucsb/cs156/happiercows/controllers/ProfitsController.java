package edu.ucsb.cs156.happiercows.controllers;

import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.errors.InvalidPageRequestException;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;
import edu.ucsb.cs156.happiercows.services.FarmerLookupService;
import edu.ucsb.cs156.happiercows.services.GameAccessService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Profits")
@RequestMapping("/api/profits")
@RestController
public class ProfitsController extends ApiController {

    @Autowired
    FarmerLookupService farmerLookupService;

    @Autowired
    ProfitRepository profitRepository;

    @Autowired
    GameAccessService gameAccessService;

    @Operation(summary = "Get all profits for a farmer as an admin or game owner")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @GetMapping("/all")
    public Iterable<Profit> allProfitsByGameId(
            @Parameter(name="userId") @RequestParam Long userId,
            @Parameter(name="gameId") @RequestParam Long gameId

    ) {

        gameAccessService.checkCanManageGame(getCurrentUser(), gameId);
        Farmer farmer = farmerLookupService.getAnyFarmer(gameId, userId);

        Iterable<Profit> profits = profitRepository.findAllByFarmer(farmer);

        return profits;
    }
    @Operation(summary = "Get all profits belonging to a user game as a user via GameID")
    @PreAuthorize("hasRole('ROLE_USER')")
    @GetMapping("/all/gameid")
    public Iterable<Profit> allProfitsByGameId(
            @Parameter(name="gameId") @RequestParam Long gameId
    ) {
        Farmer farmer = farmerLookupService.getOwnFarmer(getCurrentUser().getUser(), gameId);

        Iterable<Profit> profits = profitRepository.findAllByFarmer(farmer);

        return profits;
    }

    @Operation(summary = "Get all profits belonging to a user game as a user via GameID with pagination")
    @PreAuthorize("hasRole('ROLE_USER')")
    @GetMapping("/paged/gameid")
    public Page<Profit> allProfitsByGameIdWithPagination(
            @Parameter(name = "gameId") @RequestParam Long gameId,
            @Parameter(name = "pageNumber", description = "Page number, 0 indexed") @RequestParam(defaultValue = "0") int pageNumber,
            @Parameter(name = "pageSize", description = "Number of records per page") @RequestParam(defaultValue = "7") int pageSize

    ) {
        Farmer farmer = farmerLookupService.getOwnFarmer(getCurrentUser().getUser(), gameId);

        return pagedProfitsForFarmer(farmer, pageNumber, pageSize);
    }

    @Operation(summary = "Get paged profits for a farmer as an admin or game owner")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_INSTRUCTOR')")
    @GetMapping("/paged")
    public Page<Profit> allProfitsByGameIdAndUserIdWithPagination(
            @Parameter(name = "userId") @RequestParam Long userId,
            @Parameter(name = "gameId") @RequestParam Long gameId,
            @Parameter(name = "pageNumber", description = "Page number, 0 indexed") @RequestParam(defaultValue = "0") int pageNumber,
            @Parameter(name = "pageSize", description = "Number of records per page") @RequestParam(defaultValue = "7") int pageSize

    ) {
        gameAccessService.checkCanManageGame(getCurrentUser(), gameId);
        Farmer farmer = farmerLookupService.getAnyFarmer(gameId, userId);

        return pagedProfitsForFarmer(farmer, pageNumber, pageSize);
    }

    /**
     * Newest first, so that the first page holds the latest profits (see
     * issue #533). Profits with the same timestamp are then newest id first,
     * so that each profit is on exactly one page.
     */
    static final Sort PROFIT_ORDER = Sort.by(Sort.Order.desc("timestamp"), Sort.Order.desc("id"));

    /**
     * A page past the last one is empty. A negative page number, or a page
     * size below 1, is refused with 400 Bad Request.
     */
    private Page<Profit> pagedProfitsForFarmer(Farmer farmer, int pageNumber, int pageSize) {
        if (pageNumber < 0) {
            throw new InvalidPageRequestException("pageNumber must be 0 or more, not %d".formatted(pageNumber));
        }
        if (pageSize < 1) {
            throw new InvalidPageRequestException("pageSize must be 1 or more, not %d".formatted(pageSize));
        }
        return profitRepository.findAllByFarmer(farmer, PageRequest.of(pageNumber, pageSize, PROFIT_ORDER));
    }
}
