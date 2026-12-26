-- Branch (ADR 0021). Code and name are unique among active branches, ignoring case.

CREATE TABLE branch (
    id         UUID         PRIMARY KEY,
    code       VARCHAR(20)  NOT NULL,
    name       VARCHAR(100) NOT NULL,
    address    VARCHAR(250),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX branch_code_active_uk ON branch (lower(code)) WHERE active;
CREATE UNIQUE INDEX branch_name_active_uk ON branch (lower(name)) WHERE active;
