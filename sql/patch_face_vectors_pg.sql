-- PostgreSQL/PGVector ONLY. Run in mes_ai with the database owner.
CREATE EXTENSION IF NOT EXISTS vector;
CREATE SCHEMA IF NOT EXISTS face_auth;
REVOKE ALL ON SCHEMA face_auth FROM PUBLIC;
CREATE TABLE IF NOT EXISTS face_auth.face_vector (
  user_id BIGINT PRIMARY KEY,
  template_version VARCHAR(36) NOT NULL,
  embedding vector(128) NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
REVOKE ALL ON face_auth.face_vector FROM PUBLIC;
-- Run as the backend database role, or explicitly GRANT USAGE on schema and
-- SELECT, INSERT, UPDATE, DELETE on this table to that role. No browser access.
-- Exact cosine search is intentional for this small enrollment gallery.
