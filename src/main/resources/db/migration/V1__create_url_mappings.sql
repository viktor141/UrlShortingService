CREATE TABLE url_mappings
(
    id           BIGSERIAL                PRIMARY KEY,
    short_code   VARCHAR(50)              NOT NULL UNIQUE,
    original_url VARCHAR(2048)            NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    expires_at   TIMESTAMP WITH TIME ZONE
);
