CREATE TABLE IF NOT EXISTS access_requests (
 uid TEXT PRIMARY KEY,
 email TEXT NOT NULL,
 name TEXT NOT NULL,
 requested_at TEXT NOT NULL
);
