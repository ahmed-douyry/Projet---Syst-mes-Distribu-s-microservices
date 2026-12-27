SELECT format('CREATE ROLE credit LOGIN PASSWORD %L', :'credit_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'credit') \gexec
SELECT format('ALTER ROLE credit PASSWORD %L', :'credit_password') \gexec
SELECT 'CREATE DATABASE credit OWNER credit'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'credit') \gexec
SELECT format('CREATE ROLE credit_notification LOGIN PASSWORD %L', :'notification_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'credit_notification') \gexec
SELECT format('ALTER ROLE credit_notification PASSWORD %L', :'notification_password') \gexec
SELECT 'CREATE DATABASE credit_notification OWNER credit_notification'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'credit_notification') \gexec
