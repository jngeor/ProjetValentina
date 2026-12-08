CREATE TABLE unit_of_measure (
    id     UUID         PRIMARY KEY,
    code   VARCHAR(10)  NOT NULL,
    name   VARCHAR(100) NOT NULL,
    active BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE UNIQUE INDEX unit_of_measure_code_active_uk ON unit_of_measure (code) WHERE active;
