-- Brand (ADR 0020). The name is unique among active brands, ignoring case.

CREATE TABLE brand (
    id         UUID         PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX brand_name_active_uk ON brand (lower(name)) WHERE active;
