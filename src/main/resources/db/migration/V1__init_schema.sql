CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE IF NOT EXISTS service_request
(
    id            UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    external_id   VARCHAR(255) NOT NULL UNIQUE,
    flow_type     VARCHAR(100) NOT NULL,
    status        VARCHAR(50) NOT NULL DEFAULT 'NEW',
    payload       TEXT,
    send_attempts INTEGER NOT NULL DEFAULT 0,
    last_error    TEXT,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    business_date DATE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_service_request_status ON service_request(status);
CREATE INDEX IF NOT EXISTS idx_service_request_flow_type ON service_request(flow_type);
CREATE INDEX IF NOT EXISTS idx_service_request_business_date ON service_request(business_date);
CREATE INDEX IF NOT EXISTS idx_service_request_status_flow ON service_request(status, flow_type);

CREATE TABLE IF NOT EXISTS daily_limit
(
    limit_date DATE NOT NULL,
    flow_type  VARCHAR(100) NOT NULL,
    max_count  INTEGER NOT NULL DEFAULT 300,
    success_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (limit_date, flow_type),
    CONSTRAINT chk_max_count_positive CHECK (max_count >= 0),
    CONSTRAINT chk_success_count_positive CHECK (success_count >= 0),
    CONSTRAINT chk_success_count_max CHECK (success_count <= max_count)
);

CREATE INDEX IF NOT EXISTS idx_daily_limit_date ON daily_limit(limit_date);

CREATE TABLE IF NOT EXISTS app_toggle
(
    toggle_key   VARCHAR(255) PRIMARY KEY,
    toggle_value VARCHAR(500) NOT NULL,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS business_clock
(
    id           BIGINT PRIMARY KEY DEFAULT 1,
    flow_date DATE NOT NULL DEFAULT CURRENT_DATE,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_single_row CHECK (id = 1)
);

INSERT INTO business_clock (id, flow_date, updated_at)
VALUES (1, CURRENT_DATE, CURRENT_TIMESTAMP) ON CONFLICT (id) DO NOTHING;

INSERT INTO app_toggle (toggle_key, toggle_value, updated_at)
VALUES ('daily.limit.default.ZIP_UPLOAD', '300', CURRENT_TIMESTAMP),
       ('daily.limit.default.DEFAULT', '100', CURRENT_TIMESTAMP),
       ('demo.transfer.success-probability', '0.8', CURRENT_TIMESTAMP),
       ('demo.transfer.min-duration-seconds', '5', CURRENT_TIMESTAMP),
       ('demo.transfer.max-duration-seconds', '10', CURRENT_TIMESTAMP) ON CONFLICT (toggle_key) DO NOTHING;
