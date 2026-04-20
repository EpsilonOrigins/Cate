CREATE TABLE runs (
    id                  UUID         PRIMARY KEY,
    name                VARCHAR(64)  NOT NULL,
    phase               VARCHAR(32)  NOT NULL,
    host_namespace      VARCHAR(253),
    spec_json           TEXT         NOT NULL,
    release_status_json TEXT,
    error_message       TEXT,
    ttl_seconds         BIGINT       NOT NULL,
    created_at          TIMESTAMP    NOT NULL,
    updated_at          TIMESTAMP    NOT NULL,
    ready_at            TIMESTAMP,
    terminated_at       TIMESTAMP,
    version             BIGINT       NOT NULL
);

CREATE INDEX idx_runs_phase ON runs (phase);
CREATE INDEX idx_runs_created_at ON runs (created_at DESC);
