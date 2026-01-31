-- ===========================================
-- Zorvyn Cross-Border Validator Seed Data
-- Dynamic Configuration Initial Values
-- ===========================================

-- System Configuration (Core Settings)
INSERT INTO system_config (config_key, config_value, value_type, category, description, is_active)
VALUES 
    ('LRS_ANNUAL_LIMIT_USD', '250000', 'NUMBER', 'LRS', 'LRS annual limit per PAN in USD', true),
    ('FORM_A2_THRESHOLD_USD', '25000', 'NUMBER', 'FEMA', 'Threshold for Form A2 requirement in USD', true),
    ('HIGH_RISK_THRESHOLD', '0.7', 'NUMBER', 'RISK', 'Risk score threshold for high-risk classification', true),
    ('RATE_LIMIT_PER_PAN', '100', 'NUMBER', 'SYSTEM', 'Maximum requests per minute per PAN', true),
    ('RATE_LIMIT_WINDOW_SECONDS', '60', 'NUMBER', 'SYSTEM', 'Rate limit window in seconds', true),
    ('REGULATION_VERSION', 'FEMA_2026_v2.1', 'STRING', 'SYSTEM', 'Current regulation version', true),
    ('USD_INR_RATE', '83.50', 'NUMBER', 'EXCHANGE', 'Current USD to INR exchange rate', true),
    ('KAFKA_ENABLED', 'true', 'BOOLEAN', 'SYSTEM', 'Enable Kafka event publishing', true),
    ('WEBHOOK_ENABLED', 'false', 'BOOLEAN', 'SYSTEM', 'Enable webhook alerts', true),
    ('AUDIT_RETENTION_DAYS', '2555', 'NUMBER', 'SYSTEM', 'Audit log retention period in days (7 years)', true)
ON CONFLICT (config_key) DO NOTHING;

-- Compliance Rules (Dynamic Rules Engine)
INSERT INTO compliance_rules (rule_code, rule_name, rule_type, numeric_value, risk_weight, action, rbi_reference, priority, description, is_active)
VALUES 
    ('LRS_250K', 'LRS Annual Limit Check', 'LRS_LIMIT', 250000, 0.40, 'BLOCK', 'RBI/2023-24/94', 10, 'Block if annual remittance exceeds $250K LRS limit', true),
    ('FORM_A2_25K', 'Form A2 Threshold', 'AMOUNT_THRESHOLD', 25000, 0.15, 'REQUIRE_DOC', 'FEMA/2024/A2', 20, 'Require Form A2 for transactions above $25K', true),
    ('HIGH_VALUE_100K', 'High Value Transaction', 'AMOUNT_THRESHOLD', 100000, 0.25, 'REVIEW', 'FEMA/2024/HVT', 30, 'Flag transactions above $100K for review', true),
    ('FATF_GREY', 'FATF Grey List Country', 'FATF_COUNTRY', NULL, 0.30, 'FLAG', 'FATF/2024/GREY', 40, 'Add risk for FATF grey list countries', true),
    ('FATF_BLACK', 'FATF Black List Country', 'FATF_COUNTRY', NULL, 0.50, 'BLOCK', 'FATF/2024/BLACK', 5, 'Block transactions to FATF black list countries', true),
    ('SANCTIONED', 'Sanctioned Country', 'SANCTIONED_COUNTRY', NULL, 0.50, 'BLOCK', 'UN/OFAC/2024', 1, 'Block all transactions to sanctioned countries', true)
ON CONFLICT (rule_code) DO NOTHING;

-- Country Risk Data (FATF Grey/Black List + Risk Scores)
INSERT INTO country_risk (country_code, country_name, fatf_status, risk_score, risk_level, is_sanctioned, sanction_type, requires_enhanced_due_diligence, source, is_active)
VALUES 
    -- FATF Grey List Countries (as of 2024)
    ('AE', 'United Arab Emirates', 'GREY', 0.65, 'HIGH', false, NULL, true, 'FATF', true),
    ('TR', 'Turkey', 'GREY', 0.60, 'HIGH', false, NULL, true, 'FATF', true),
    ('JO', 'Jordan', 'GREY', 0.55, 'MEDIUM', false, NULL, true, 'FATF', true),
    ('ML', 'Mali', 'GREY', 0.70, 'HIGH', false, NULL, true, 'FATF', true),
    ('MZ', 'Mozambique', 'GREY', 0.65, 'HIGH', false, NULL, true, 'FATF', true),
    ('SS', 'South Sudan', 'GREY', 0.75, 'VERY_HIGH', false, NULL, true, 'FATF', true),
    ('TZ', 'Tanzania', 'GREY', 0.60, 'HIGH', false, NULL, true, 'FATF', true),
    ('VN', 'Vietnam', 'GREY', 0.50, 'MEDIUM', false, NULL, true, 'FATF', true),
    ('YE', 'Yemen', 'GREY', 0.80, 'VERY_HIGH', false, NULL, true, 'FATF', true),
    ('PH', 'Philippines', 'GREY', 0.55, 'MEDIUM', false, NULL, true, 'FATF', true),
    ('CM', 'Cameroon', 'GREY', 0.60, 'HIGH', false, NULL, true, 'FATF', true),
    ('HR', 'Croatia', 'GREY', 0.45, 'MEDIUM', false, NULL, true, 'FATF', true),
    
    -- FATF Black List Countries
    ('KP', 'North Korea', 'BLACK', 1.00, 'PROHIBITED', true, 'UN', true, 'FATF', true),
    ('IR', 'Iran', 'BLACK', 0.95, 'PROHIBITED', true, 'OFAC', true, 'FATF', true),
    ('MM', 'Myanmar', 'BLACK', 0.90, 'PROHIBITED', true, 'UN', true, 'FATF', true),
    
    -- Low Risk Countries
    ('US', 'United States', 'WHITE', 0.10, 'LOW', false, NULL, false, 'RBI', true),
    ('GB', 'United Kingdom', 'WHITE', 0.10, 'LOW', false, NULL, false, 'RBI', true),
    ('DE', 'Germany', 'WHITE', 0.10, 'LOW', false, NULL, false, 'RBI', true),
    ('JP', 'Japan', 'WHITE', 0.08, 'LOW', false, NULL, false, 'RBI', true),
    ('SG', 'Singapore', 'WHITE', 0.12, 'LOW', false, NULL, false, 'RBI', true),
    ('AU', 'Australia', 'WHITE', 0.10, 'LOW', false, NULL, false, 'RBI', true),
    ('CA', 'Canada', 'WHITE', 0.10, 'LOW', false, NULL, false, 'RBI', true),
    ('FR', 'France', 'WHITE', 0.10, 'LOW', false, NULL, false, 'RBI', true),
    ('NL', 'Netherlands', 'WHITE', 0.12, 'LOW', false, NULL, false, 'RBI', true),
    ('CH', 'Switzerland', 'WHITE', 0.15, 'LOW', false, NULL, false, 'RBI', true)
ON CONFLICT (country_code) DO NOTHING;

-- RBI Purpose Codes (Comprehensive List)
INSERT INTO purpose_codes (code, category, description, full_description, requires_documentation, is_lrs_applicable, rbi_circular_ref, is_active)
VALUES 
    -- Personal Remittances (P Category)
    ('P0001', 'P', 'Education', 'Education expenses including tuition fees, hostel, living expenses', true, true, 'FEMA/2024/EDU', true),
    ('P0002', 'P', 'Medical Treatment', 'Medical treatment abroad and related expenses', true, true, 'FEMA/2024/MED', true),
    ('P0003', 'P', 'Travel', 'Private visits abroad including tourism', false, true, 'FEMA/2024/TRV', true),
    ('P0004', 'P', 'Maintenance', 'Maintenance of close relatives abroad', true, true, 'FEMA/2024/MNT', true),
    ('P0005', 'P', 'Gift/Donation', 'Gifts or donations to persons abroad', true, true, 'FEMA/2024/GFT', true),
    ('P0006', 'P', 'Employment', 'Going abroad for employment', false, true, 'FEMA/2024/EMP', true),
    ('P0007', 'P', 'Emigration', 'Emigration expenses', true, true, 'FEMA/2024/EMG', true),
    ('P0008', 'P', 'Immigration', 'Immigration fees and related expenses', true, true, 'FEMA/2024/IMG', true),
    
    -- Service Payments (S Category)
    ('S0101', 'S', 'Business Travel', 'Business travel expenses', false, true, 'FEMA/2024/BTR', true),
    ('S0102', 'S', 'Consultancy', 'Consultancy and professional services', true, false, 'FEMA/2024/CNS', true),
    ('S0103', 'S', 'Technology Services', 'IT and technology service payments', true, false, 'FEMA/2024/TEC', true),
    ('S0104', 'S', 'Royalty', 'Royalty and licensing fees', true, false, 'FEMA/2024/ROY', true),
    ('S0105', 'S', 'Training', 'Training and skill development', true, true, 'FEMA/2024/TRN', true),
    
    -- Capital Account (C Category)  
    ('C0001', 'C', 'Investment Abroad', 'Investment in overseas companies', true, true, 'FEMA/2024/INV', true),
    ('C0002', 'C', 'Property Purchase', 'Purchase of immovable property abroad', true, true, 'FEMA/2024/PRP', true),
    
    -- Trade Related (T Category)
    ('P0101', 'P', 'Import Payment', 'Payment for import of goods', true, false, 'FEMA/2024/IMP', true),
    ('P0102', 'P', 'Trade Settlement', 'Trade settlement and advance payments', true, false, 'FEMA/2024/TRD', true),
    ('P0103', 'P', 'Freight Payment', 'Freight and shipping payments', true, false, 'FEMA/2024/FRT', true)
ON CONFLICT (code) DO NOTHING;
