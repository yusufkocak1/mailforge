-- Postfix and Dovecot read the database as mail_reader. Flyway's baseline
-- creates the role without LOGIN (it does not know the password), so this
-- runs on every deploy: it creates the role if missing and sets LOGIN and
-- the password from DB_READER_PASSWORD (a changed .env takes effect too).
-- Run with: psql -v reader_password=... -f ensure-reader.sql
SELECT 'CREATE ROLE mail_reader' WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'mail_reader')\gexec
ALTER ROLE mail_reader LOGIN PASSWORD :'reader_password';
