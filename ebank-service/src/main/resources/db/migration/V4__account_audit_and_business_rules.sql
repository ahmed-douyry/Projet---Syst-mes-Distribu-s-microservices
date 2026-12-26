CREATE TABLE bank_account_audit (
  id UUID PRIMARY KEY,
  account_id VARCHAR(255) NOT NULL REFERENCES bank_account(id),
  actor_subject VARCHAR(128) NOT NULL,
  action VARCHAR(32) NOT NULL,
  old_status VARCHAR(16) NOT NULL,
  new_status VARCHAR(16) NOT NULL,
  reason VARCHAR(1000),
  correlation_id VARCHAR(128) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_bank_account_audit_created ON bank_account_audit(created_at DESC);

CREATE TABLE business_rule (
  rule_key VARCHAR(80) PRIMARY KEY,
  rule_value VARCHAR(100) NOT NULL,
  updated_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
INSERT INTO business_rule(rule_key, rule_value, updated_by) VALUES
 ('max-accounts-per-client', '5', 'system'),
 ('withdrawal-limit-mad', '5000.00', 'system'),
 ('transfer-limit-mad', '20000.00', 'system'),
 ('savings-interest-rate', '2.00', 'system')
ON CONFLICT (rule_key) DO NOTHING;
