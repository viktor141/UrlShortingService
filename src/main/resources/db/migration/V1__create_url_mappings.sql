CREATE TABLE url_mappings
(
    id           BIGSERIAL    PRIMARY KEY,
    short_code   VARCHAR(50)  NOT NULL UNIQUE,
    original_url VARCHAR(2048) NOT NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT NOW(),
    expires_at   TIMESTAMP
);

CREATE INDEX idx_url_mappings_short_code ON url_mappings (short_code);
