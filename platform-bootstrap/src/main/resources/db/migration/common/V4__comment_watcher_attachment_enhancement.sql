-- Comment threads (1-level reply + soft delete + GitHub sync), Watchers (PostgreSQL 16 & H2 MODE=PostgreSQL compatible)

ALTER TABLE tracker_issue_comment ADD COLUMN parent_comment_id BIGINT;
ALTER TABLE tracker_issue_comment ADD COLUMN edited BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE tracker_issue_comment ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE tracker_issue_comment ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE tracker_issue_comment ADD COLUMN external_source VARCHAR(24);
ALTER TABLE tracker_issue_comment ADD COLUMN external_comment_id BIGINT;
ALTER TABLE tracker_issue_comment ADD COLUMN external_author_name VARCHAR(120);

ALTER TABLE tracker_issue_comment
    ADD CONSTRAINT fk_comment_parent FOREIGN KEY (parent_comment_id) REFERENCES tracker_issue_comment(id) ON DELETE CASCADE;

CREATE INDEX idx_comment_parent ON tracker_issue_comment(parent_comment_id, id);
CREATE UNIQUE INDEX uk_comment_external ON tracker_issue_comment(external_source, external_comment_id);

CREATE TABLE tracker_issue_watcher (
    issue_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (issue_id, user_id),
    CONSTRAINT fk_watcher_issue FOREIGN KEY (issue_id) REFERENCES tracker_issue(id) ON DELETE CASCADE,
    CONSTRAINT fk_watcher_user FOREIGN KEY (user_id) REFERENCES nexus_user(id) ON DELETE CASCADE
);

CREATE INDEX idx_watcher_user ON tracker_issue_watcher(user_id);
