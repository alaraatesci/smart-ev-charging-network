package edu.yeditepe.comp301.evcharging.billing.bill;

/**
 * Payment is simulated: the demo treats every invoice as paid as soon as it is created.
 * Real payment states (PENDING, FAILED ...) would be added here if a payment step is introduced.
 */
public enum PaymentStatus {
    SIMULATED_PAID
}
