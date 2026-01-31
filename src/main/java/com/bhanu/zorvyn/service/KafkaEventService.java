package com.bhanu.zorvyn.service;

import com.bhanu.zorvyn.domain.AuditLog;
import com.bhanu.zorvyn.dto.ValidateResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaEventService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final DynamicConfigService dynamicConfigService;

    @Value("${zorvyn.kafka.topics.validation-events:validation-events}")
    private String validationEventsTopic;

    @Value("${zorvyn.kafka.topics.alerts:compliance-alerts}")
    private String alertsTopic;

    @Value("${zorvyn.kafka.topics.override-events:override-events}")
    private String overrideEventsTopic;

    @Value("${zorvyn.kafka.enabled:true}")
    private boolean kafkaEnabled;

    public Mono<Void> publishValidationEvent(ValidateResponse response) {
        if (!kafkaEnabled) {
            return Mono.empty();
        }

        return Mono.fromCallable(() -> {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", "VALIDATION_COMPLETED");
            event.put("txnId", response.getTxnId());
            event.put("status", response.getStatus().name());
            event.put("riskScore", response.getRiskScore());
            event.put("reasons", response.getReasons());
            event.put("processingTimeMs", response.getProcessingTimeMs());
            event.put("timestamp", response.getTimestamp().toString());
            
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(validationEventsTopic, response.getTxnId(), message);
            
            // If blocked, also send to alerts topic
            if (response.getStatus() == ValidateResponse.ValidationStatus.BLOCK) {
                publishAlert(response);
            }
            
            return null;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .then()
        .doOnSuccess(v -> log.debug("Published validation event: {}", response.getTxnId()))
        .doOnError(e -> log.error("Failed to publish validation event", e))
        .onErrorResume(e -> Mono.empty()); // Don't fail validation if Kafka fails
    }

    private void publishAlert(ValidateResponse response) {
        try {
            Map<String, Object> alert = new HashMap<>();
            alert.put("alertType", "TRANSACTION_BLOCKED");
            alert.put("severity", response.getRiskScore().doubleValue() > 0.8 ? "HIGH" : "MEDIUM");
            alert.put("txnId", response.getTxnId());
            alert.put("status", response.getStatus().name());
            alert.put("riskScore", response.getRiskScore());
            alert.put("reasons", response.getReasons());
            alert.put("requiredAction", "COMPLIANCE_REVIEW");
            alert.put("timestamp", Instant.now().toString());

            String message = objectMapper.writeValueAsString(alert);
            kafkaTemplate.send(alertsTopic, response.getTxnId(), message);
            
            log.info("Published compliance alert for blocked transaction: {}", response.getTxnId());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize alert", e);
        }
    }

    /**
     * Publish override event
     */
    public Mono<Void> publishOverrideEvent(AuditLog auditLog, AuditLog.OverrideInfo overrideInfo) {
        if (!kafkaEnabled) {
            return Mono.empty();
        }

        return Mono.fromCallable(() -> {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", "OVERRIDE_APPLIED");
            event.put("overrideId", overrideInfo.getOverrideId());
            event.put("txnId", auditLog.getTxnId());
            event.put("pan", maskPan(auditLog.getPan()));
            event.put("previousDecision", overrideInfo.getPreviousDecision());
            event.put("newDecision", overrideInfo.getNewDecision());
            event.put("reason", overrideInfo.getReason());
            event.put("officerId", overrideInfo.getComplianceOfficerId());
            event.put("rbiExemptionRef", overrideInfo.getRbiExemptionRef());
            event.put("timestamp", overrideInfo.getTimestamp().toString());
            event.put("expiresAt", overrideInfo.getExpiresAt() != null ? 
                overrideInfo.getExpiresAt().toString() : null);

            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(overrideEventsTopic, overrideInfo.getOverrideId(), message);
            
            return null;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .then()
        .doOnSuccess(v -> log.info("Published override event: {}", overrideInfo.getOverrideId()))
        .doOnError(e -> log.error("Failed to publish override event", e))
        .onErrorResume(e -> Mono.empty());
    }

    /**
     * Publish high-risk alert
     */
    public Mono<Void> publishHighRiskAlert(String txnId, String pan, double riskScore, String reason) {
        if (!kafkaEnabled) {
            return Mono.empty();
        }

        return Mono.fromCallable(() -> {
            Map<String, Object> alert = new HashMap<>();
            alert.put("alertType", "HIGH_RISK_TRANSACTION");
            alert.put("severity", "CRITICAL");
            alert.put("txnId", txnId);
            alert.put("pan", maskPan(pan));
            alert.put("riskScore", riskScore);
            alert.put("reason", reason);
            alert.put("requiredAction", "IMMEDIATE_REVIEW");
            alert.put("timestamp", Instant.now().toString());

            String message = objectMapper.writeValueAsString(alert);
            kafkaTemplate.send(alertsTopic, txnId, message);
            
            return null;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .then()
        .doOnSuccess(v -> log.warn("Published high-risk alert for txnId: {}", txnId));
    }

    /**
     * Publish system health event
     */
    public Mono<Void> publishSystemHealthEvent(String component, String status, Map<String, Object> metrics) {
        if (!kafkaEnabled) {
            return Mono.empty();
        }

        return Mono.fromCallable(() -> {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", "SYSTEM_HEALTH");
            event.put("component", component);
            event.put("status", status);
            event.put("metrics", metrics);
            event.put("timestamp", Instant.now().toString());

            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("system-health", component, message);
            
            return null;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .then();
    }

    private String maskPan(String pan) {
        if (pan == null || pan.length() < 4) return "****";
        return pan.substring(0, 4) + "******";
    }
}
