-- H2 lightweight profile index alignment (pg_trgm is PostgreSQL-only)
CREATE INDEX idx_h2_issue_title ON tracker_issue(title);
CREATE INDEX idx_h2_page_title ON wiki_page(title);
