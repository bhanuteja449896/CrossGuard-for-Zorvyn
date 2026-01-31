package com.bhanu.zorvyn.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "audit_logs")
@CompoundIndex(name = "pan_timestamp_idx", def = "{'pan': 1, 'timestamp': -1}")
public class AuditLog {

    @Id
    private String id;

    @Indexed
    @Field("txn_id")
    private String txnId;

    @Indexed
    @Field("pan")
    private String pan;

    @Field("zorvyn_client_id")
    private String zorvynClientId;

    @Field("decision")
    private String decision; // APPROVE, BLOCK, REVIEW

    @Field("risk_score")
    private BigDecimal riskScore;

    @Field("amount_usd")
    private BigDecimal amountUsd;

    @Field("payee_country")
    private String payeeCountry;

    @Field("purpose_code")
    private String purposeCode;

    @Field("annual_remit_ytd")
    private BigDecimal annualRemitYtd;

    @Field("reasons")
    private List<String> reasons;

    @Field("required_docs")
    private List<String> requiredDocs;

    @Field("rbi_ref")
    private String rbiRef;

    @Field("rules_evaluated")
    private List<RuleEvaluation> rulesEvaluated;

    @Field("swift_details")
    private SwiftDetails swiftDetails;

    @Field("client_ip")
    private String clientIp;

    @Field("user_agent")
    private String userAgent;

    @Field("request_headers")
    private Map<String, String> requestHeaders;

    @Field("processing_time_ms")
    private Long processingTimeMs;

    @Indexed
    @Field("timestamp")
    private Instant timestamp;

    @Field("override_details")
    private OverrideInfo overrideDetails;

    @Field("client_txn_ref")
    private String clientTxnRef;

    @Field("batch_id")
    private String batchId;

    @Field("regulation_version")
    private String regulationVersion;

    /**
     * Individual rule evaluation result
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RuleEvaluation {
        private String ruleId;
        private String ruleName;
        private boolean passed;
        private BigDecimal riskContribution;
        private String message;
        private Long evaluationTimeMs;
    }

    /**
     * SWIFT message details for audit
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SwiftDetails {
        private String sender;
        private String receiver;
        private String currency;
        private String orderingCustomerAccount;
        private String beneficiaryAccount;
    }

    /**
     * Override information if transaction was manually overridden
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OverrideInfo {
        private String overrideId;
        private String previousDecision;
        private String newDecision;
        private String reason;
        private String complianceOfficerId;
        private List<String> verifiedDocuments;
        private String rbiExemptionRef;
        private Instant timestamp;
        private Instant expiresAt;
    }
}
