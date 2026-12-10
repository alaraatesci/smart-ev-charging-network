package edu.yeditepe.comp301.evcharging.billing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Billing Service: consumes ChargingSessionCompleted events from RabbitMQ, creates one invoice per session
 * and exposes the authenticated user's invoices. Payment is simulated.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class BillingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingServiceApplication.class, args);
    }
}
