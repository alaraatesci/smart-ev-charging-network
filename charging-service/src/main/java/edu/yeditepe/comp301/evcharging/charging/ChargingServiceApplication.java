package edu.yeditepe.comp301.evcharging.charging;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Charging Service: starts and stops simulated charging sessions for confirmed reservations
 * and publishes a ChargingSessionCompleted event when a session ends.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class ChargingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChargingServiceApplication.class, args);
    }
}
