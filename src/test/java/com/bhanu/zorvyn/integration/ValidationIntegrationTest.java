package com.bhanu.zorvyn.integration;

import com.bhanu.zorvyn.dto.ValidateRequest;
import com.bhanu.zorvyn.dto.ValidateResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class ValidationIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private WebTestClient webTestClient;

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("postgres:15-alpine"))
            .withDatabaseName("zorvyn_test")
            .withUsername("test")
            .withPassword("test")
            .withInitScript("schema.sql");

    @Container
    static MongoDBContainer mongodb = new MongoDBContainer(
            DockerImageName.parse("mongo:7"));

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(
            DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @Container
    static KafkaContainer kafka = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.4.0"));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        // PostgreSQL R2DBC
        registry.add("spring.r2dbc.url", () ->
                String.format("r2dbc:postgresql://%s:%d/%s",
                        postgres.getHost(),
                        postgres.getFirstMappedPort(),
                        postgres.getDatabaseName()));
        registry.add("spring.r2dbc.username", postgres::getUsername);
        registry.add("spring.r2dbc.password", postgres::getPassword);

        // MongoDB
        registry.add("spring.data.mongodb.uri", mongodb::getReplicaSetUrl);

        // Redis
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));

        // Kafka
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        
        // Disable Kafka for integration tests
        registry.add("zorvyn.kafka.enabled", () -> "false");
    }

    @Test
    @DisplayName("Full integration test - Validate transaction end-to-end")
    void shouldValidateTransactionEndToEnd() {
        // Given
        ValidateRequest request = new ValidateRequest();
        request.setPan("ABCDE1234F");
        request.setAmountUsd(BigDecimal.valueOf(10000));
        request.setDestinationCountry("US");
        request.setPurposeCode("P0001");
        request.setBeneficiaryName("John Doe");
        request.setBeneficiaryAccount("1234567890");
        request.setBeneficiaryBank("CITIUS33");
        request.setClientId("ZORVYN001");

        // When & Then
        webTestClient
                .mutate()
                .responseTimeout(Duration.ofSeconds(30))
                .build()
                .post()
                .uri("/api/v1/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer test-token")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody(ValidateResponse.class)
                .value(response -> {
                    assertThat(response.getTransactionId()).isNotNull();
                    assertThat(response.getStatus()).isIn("APPROVED", "FLAGGED", "BLOCKED");
                    assertThat(response.getRiskScore()).isNotNull();
                    assertThat(response.getTimestamp()).isNotNull();
                });
    }

    @Test
    @DisplayName("Integration test - Check user limits")
    void shouldReturnUserLimits() {
        String pan = "ABCDE1234F";

        webTestClient
                .get()
                .uri("/api/v1/limits/{pan}", pan)
                .header("Authorization", "Bearer test-token")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.pan").isEqualTo(pan)
                .jsonPath("$.financialYear").exists()
                .jsonPath("$.annualLimit").exists();
    }

    @Test
    @DisplayName("Integration test - Health check endpoint")
    void shouldReturnHealthStatus() {
        webTestClient
                .get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    @DisplayName("Integration test - Prometheus metrics endpoint")
    void shouldExposePrometheusMetrics() {
        webTestClient
                .get()
                .uri("/actuator/prometheus")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(body -> {
                    assertThat(body).contains("jvm_memory");
                    assertThat(body).contains("http_server_requests");
                });
    }
}
