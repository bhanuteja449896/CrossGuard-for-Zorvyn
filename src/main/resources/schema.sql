-- ===========================================
-- Zorvyn Cross-Border Validator Schema
-- PostgreSQL Database Schema
-- ===========================================

-- Limit Tracker Table
CREATE TABLE IF NOT EXISTS limit_tracker (
    id BIGSERIAL PRIMARY KEY,
    pan VARCHAR(10) NOT NULL,
    annual_remit_usd DECIMAL(15, 2) NOT NULL DEFAULT 0,
    financial_year VARCHAR(9) NOT NULL,
    risk_score DECIMAL(5, 4) DEFAULT 0,
    last_updated TIMESTAMP DEFAULT NOW(),
    required_docs TEXT DEFAULT '[]',
    created_at TIMESTAMP DEFAULT NOW(),
    zorvyn_client_id VARCHAR(50),
    UNIQUE(pan, financial_year)
);

CREATE INDEX IF NOT EXISTS idx_limit_tracker_pan ON limit_tracker(pan);
CREATE INDEX IF NOT EXISTS idx_limit_tracker_fy ON limit_tracker(financial_year);
CREATE INDEX IF NOT EXISTS idx_limit_tracker_client ON limit_tracker(zorvyn_client_id);

-- Compliance Rules Table (Dynamic Rules)
CREATE TABLE IF NOT EXISTS compliance_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(50) UNIQUE NOT NULL,
    rule_name VARCHAR(200) NOT NULL,
    rule_type VARCHAR(50) NOT NULL,
    rule_value TEXT,
    numeric_value DECIMAL(15, 4),
    risk_weight DECIMAL(5, 4) DEFAULT 0,
    action VARCHAR(20) NOT NULL,
    required_documents TEXT DEFAULT '[]',
    rbi_reference VARCHAR(100),
    effective_from TIMESTAMP,
    effective_to TIMESTAMP,
    is_active BOOLEAN DEFAULT TRUE,
    priority INT DEFAULT 100,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    created_by VARCHAR(50),
    description TEXT
);

CREATE INDEX IF NOT EXISTS idx_compliance_rules_type ON compliance_rules(rule_type);
CREATE INDEX IF NOT EXISTS idx_compliance_rules_active ON compliance_rules(is_active);
CREATE INDEX IF NOT EXISTS idx_compliance_rules_effective ON compliance_rules(effective_from, effective_to);

-- Country Risk Table (FATF Grey/Black List)
CREATE TABLE IF NOT EXISTS country_risk (
    id BIGSERIAL PRIMARY KEY,
    country_code VARCHAR(2) UNIQUE NOT NULL,
    country_name VARCHAR(100) NOT NULL,
    fatf_status VARCHAR(10) DEFAULT 'WHITE',
    risk_score DECIMAL(5, 4) DEFAULT 0,
    risk_level VARCHAR(20) DEFAULT 'LOW',
    is_sanctioned BOOLEAN DEFAULT FALSE,
    sanction_type VARCHAR(50),
    max_transaction_usd DECIMAL(15, 2),
    requires_enhanced_due_diligence BOOLEAN DEFAULT FALSE,
    required_documents TEXT DEFAULT '[]',
    allowed_purpose_codes TEXT,
    effective_from TIMESTAMP,
    effective_to TIMESTAMP,
    is_active BOOLEAN DEFAULT TRUE,
    last_review_date TIMESTAMP,
    source VARCHAR(50) DEFAULT 'RBI',
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_country_risk_code ON country_risk(country_code);
CREATE INDEX IF NOT EXISTS idx_country_risk_fatf ON country_risk(fatf_status);
CREATE INDEX IF NOT EXISTS idx_country_risk_active ON country_risk(is_active);

-- Purpose Codes Table (RBI Purpose Codes)
CREATE TABLE IF NOT EXISTS purpose_codes (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(10) UNIQUE NOT NULL,
    category VARCHAR(5) NOT NULL,
    description VARCHAR(200) NOT NULL,
    full_description TEXT,
    requires_documentation BOOLEAN DEFAULT FALSE,
    required_documents TEXT DEFAULT '[]',
    max_amount_usd DECIMAL(15, 2),
    allowed_countries TEXT,
    restricted_countries TEXT,
    is_lrs_applicable BOOLEAN DEFAULT TRUE,
    is_active BOOLEAN DEFAULT TRUE,
    effective_from TIMESTAMP,
    effective_to TIMESTAMP,
    rbi_circular_ref VARCHAR(100),
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_purpose_codes_code ON purpose_codes(code);
CREATE INDEX IF NOT EXISTS idx_purpose_codes_category ON purpose_codes(category);
CREATE INDEX IF NOT EXISTS idx_purpose_codes_active ON purpose_codes(is_active);

-- System Configuration Table
CREATE TABLE IF NOT EXISTS system_config (
    id BIGSERIAL PRIMARY KEY,
    config_key VARCHAR(100) UNIQUE NOT NULL,
    config_value TEXT NOT NULL,
    value_type VARCHAR(20) DEFAULT 'STRING',
    category VARCHAR(50) NOT NULL,
    description TEXT,
    is_encrypted BOOLEAN DEFAULT FALSE,
    is_active BOOLEAN DEFAULT TRUE,
    effective_from TIMESTAMP,
    effective_to TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    updated_by VARCHAR(50)
);

CREATE INDEX IF NOT EXISTS idx_system_config_key ON system_config(config_key);
CREATE INDEX IF NOT EXISTS idx_system_config_category ON system_config(category);
CREATE INDEX IF NOT EXISTS idx_system_config_active ON system_config(is_active);
