CREATE TABLE IF NOT EXISTS telegram_pairing_code (
    code VARCHAR(8) PRIMARY KEY,
    subject VARCHAR(160) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    verified_email VARCHAR(320)
);
CREATE INDEX IF NOT EXISTS idx_telegram_pairing_subject ON telegram_pairing_code(subject);
CREATE INDEX IF NOT EXISTS idx_telegram_pairing_expiry ON telegram_pairing_code(expires_at);
