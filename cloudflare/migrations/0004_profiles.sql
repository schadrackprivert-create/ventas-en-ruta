CREATE TABLE IF NOT EXISTS account_profiles (
 uid TEXT PRIMARY KEY,
 company_id TEXT NOT NULL,
 name TEXT NOT NULL,
 image_base64 TEXT,
 updated_at TEXT NOT NULL
);
