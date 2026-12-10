package edu.yeditepe.comp301.evcharging.billing.bill;

import java.util.List;

import edu.yeditepe.comp301.evcharging.billing.config.AuthenticatedUser;
import edu.yeditepe.comp301.evcharging.billing.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/billing")
@Tag(name = "Bills", description = "Invoices of the authenticated user (created asynchronously via RabbitMQ)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@ApiResponse(responseCode = "401", description = "Missing, invalid or expired JWT",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class BillingController {

    private final BillingService billingService;
    private final AuthenticatedUser authenticatedUser;

    public BillingController(BillingService billingService, AuthenticatedUser authenticatedUser) {
        this.billingService = billingService;
        this.authenticatedUser = authenticatedUser;
    }

    @GetMapping("/bills")
    @Operation(summary = "List the caller's bills, newest first",
            description = "With sessionId, returns at most one bill. An empty list for a completed session means "
                    + "the invoice is still being prepared (the event has not been processed yet).")
    @ApiResponse(responseCode = "200", description = "Bills of the authenticated user")
    public List<BillResponse> listBills(
            @Parameter(description = "Only the bill of this charging session", example = "15")
            @RequestParam(required = false) Long sessionId,
            @AuthenticationPrincipal Jwt jwt) {
        return billingService.billsForUser(authenticatedUser.userId(jwt), sessionId).stream()
                .map(BillResponse::from)
                .toList();
    }

    @GetMapping("/bills/{billId}")
    @Operation(summary = "Get one of the caller's bills")
    @ApiResponse(responseCode = "200", description = "Bill found")
    @ApiResponse(responseCode = "403", description = "Bill belongs to another user", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Bill not found", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public BillResponse getBill(@PathVariable long billId, @AuthenticationPrincipal Jwt jwt) {
        return BillResponse.from(billingService.getBill(billId, authenticatedUser.userId(jwt)));
    }
}
