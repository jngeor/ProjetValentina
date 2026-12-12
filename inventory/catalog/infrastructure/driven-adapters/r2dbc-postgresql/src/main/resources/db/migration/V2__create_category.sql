CREATE TABLE category (
    id                 UUID         PRIMARY KEY,
    name               VARCHAR(100) NOT NULL,
    description        VARCHAR(255),
    parent_category_id UUID         CONSTRAINT category_parent_category_id_fk REFERENCES category (id),
    active             BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE UNIQUE INDEX category_parent_name_active_uk
    ON category (parent_category_id, lower(name)) NULLS NOT DISTINCT
    WHERE active;
