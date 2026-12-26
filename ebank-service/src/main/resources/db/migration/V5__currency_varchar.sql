-- Hibernate validates String currency fields as VARCHAR(3). Earlier migrations
-- created fixed-width CHAR(3) columns, which fails validation on existing data.
ALTER TABLE account_opening_request
    ALTER COLUMN currency TYPE VARCHAR(3) USING btrim(currency);

ALTER TABLE bank_account
    ALTER COLUMN currency TYPE VARCHAR(3) USING btrim(currency);
