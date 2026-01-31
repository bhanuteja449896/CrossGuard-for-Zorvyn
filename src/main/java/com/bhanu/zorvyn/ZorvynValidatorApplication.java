package com.bhanu.zorvyn;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.mongodb.config.EnableReactiveMongoAuditing;
import org.springframework.data.r2dbc.config.EnableR2dbcAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Zorvyn Cross-Border Payment Validator Application
 * 
 * Production-ready FEMA/RBI compliance microservice for validating
 * cross-border payments for Indian SMEs.
 * 
 * Features:
 * - LRS Limit validation ($250K annual)
 * - FATF Grey List country detection
 * - RBI Purpose Code validation
 * - Real-time risk scoring
 * - Dynamic regulation updates
 */
@SpringBootApplication
@EnableR2dbcAuditing
@EnableReactiveMongoAuditing
@EnableScheduling
@OpenAPIDefinition(
    info = @Info(
        title = "Zorvyn Cross-Border Payment Validator API",
        version = "1.0.0",
        description = "Production-ready FEMA/RBI compliance microservice for cross-border payment validation. " +
                      "Supports LRS limits, FATF grey-list countries, RBI purpose codes, and real-time risk scoring.",
        contact = @Contact(
            name = "Bhanu Teja",
            email = "bhanuteja@zorvyn.com",
            url = "https://github.com/bhanuteja449896"
        ),
        license = @License(
            name = "MIT License",
            url = "https://opensource.org/licenses/MIT"
        )
    ),
    servers = {
        @Server(url = "http://localhost:8080", description = "Local Development"),
        @Server(url = "https://api.zorvyn.com", description = "Production")
    }
)
public class ZorvynValidatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(ZorvynValidatorApplication.class, args);
    }
}
