ALTER TABLE bank_notification ALTER COLUMN reference TYPE VARCHAR(128);
ALTER TABLE bank_notification ALTER COLUMN decision TYPE VARCHAR(80);
ALTER TABLE bank_notification DROP CONSTRAINT IF EXISTS uq_notification_decision;
