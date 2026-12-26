-- PostgreSQL pg_trgm GIN indexes for fast Korean and English substring search

CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_issue_title_trgm ON tracker_issue USING GIN (LOWER(title) gin_trgm_ops);
CREATE INDEX idx_issue_desc_trgm ON tracker_issue USING GIN (LOWER(COALESCE(description_text, '')) gin_trgm_ops);
CREATE INDEX idx_page_title_trgm ON wiki_page USING GIN (LOWER(title) gin_trgm_ops);
CREATE INDEX idx_page_text_trgm ON wiki_page USING GIN (LOWER(COALESCE(plain_text, '')) gin_trgm_ops);
