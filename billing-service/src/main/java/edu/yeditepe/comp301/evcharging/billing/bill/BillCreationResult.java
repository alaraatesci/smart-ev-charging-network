package edu.yeditepe.comp301.evcharging.billing.bill;

/**
 * @param created false when a bill for the session already existed (duplicate event delivery)
 */
public record BillCreationResult(Bill bill, boolean created) {
}
