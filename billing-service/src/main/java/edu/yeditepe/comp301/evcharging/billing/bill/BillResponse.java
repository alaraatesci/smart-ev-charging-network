package edu.yeditepe.comp301.evcharging.billing.bill;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Invoice for a completed charging session")
public record BillResponse(
        @Schema(example = "3") Long id,
        @Schema(description = "Charging session that was billed", example = "15") Long sessionId,
        @Schema(example = "demo-user-1") String userId,
        @Schema(example = "12.000") BigDecimal energyKwh,
        @Schema(description = "Price locked at reservation time", example = "8.0000") BigDecimal pricePerKwh,
        @Schema(description = "energyKwh x pricePerKwh, rounded HALF_UP to 2 decimals", example = "96.00")
        BigDecimal amount,
        @Schema(example = "TRY") String currency,
        @Schema(example = "SIMULATED_PAID") PaymentStatus paymentStatus,
        @Schema(example = "2026-12-05T12:31:00Z") Instant sessionCompletedAt,
        @Schema(example = "2026-12-05T12:31:02Z") Instant createdAt) {

    public static BillResponse from(Bill bill) {
        return new BillResponse(bill.getId(), bill.getSessionId(), bill.getUserId(), bill.getEnergyKwh(),
                bill.getPricePerKwh(), bill.getAmount(), bill.getCurrency(), bill.getPaymentStatus(),
                bill.getSessionCompletedAt(), bill.getCreatedAt());
    }
}
