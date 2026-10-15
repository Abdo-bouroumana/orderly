-- Rights of the application account (least privilege).
-- The account itself is created outside Flyway (database/init in development),
-- because creating accounts with passwords is an administrator's job.
--
-- Nothing below grants DELETE except on refresh_tokens: users are soft-deleted,
-- and orders, return requests and audit entries are never deleted (BR-06).

GRANT SELECT, INSERT, UPDATE ON users, orders, return_requests, password_tokens TO "${app_user}";

-- Expired sessions are cleaned up by a scheduled job
GRANT SELECT, INSERT, UPDATE, DELETE ON refresh_tokens TO "${app_user}";

-- Audit log: insert and read only, never modify or delete (AUD-02)
GRANT SELECT, INSERT ON audit_log TO "${app_user}";

-- Needed to generate ids on insert (identity columns use sequences)
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO "${app_user}";
