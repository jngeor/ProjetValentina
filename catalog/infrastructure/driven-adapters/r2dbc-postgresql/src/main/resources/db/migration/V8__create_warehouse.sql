-- Warehouse (ADR 0022). It belongs to a branch. The code is unique among all active warehouses; the name, among the
-- active warehouses of the same branch. Both ignore case.

CREATE TABLE warehouse (
    id         UUID         PRIMARY KEY,
    branch_id  UUID         NOT NULL CONSTRAINT warehouse_branch_id_fk REFERENCES branch (id),
    code       VARCHAR(20)  NOT NULL,
    name       VARCHAR(100) NOT NULL,
    address    VARCHAR(250),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX warehouse_code_active_uk ON warehouse (lower(code)) WHERE active;
CREATE UNIQUE INDEX warehouse_branch_name_active_uk ON warehouse (branch_id, lower(name)) WHERE active;
