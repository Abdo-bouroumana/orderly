-- The founder account (decision D1). It must be the first row of "users"
-- so that it gets id = 1. The values come from Flyway placeholders, which are
-- set from environment variables: nothing personal or secret is stored here.

INSERT INTO users (first_name, last_name, email, password_hash, role, status)
VALUES (
    '${founder_first_name}',
    '${founder_last_name}',
    lower('${founder_email}'),
    '${founder_password_hash}',
    'ADMIN',
    'ACTIVE'
);
