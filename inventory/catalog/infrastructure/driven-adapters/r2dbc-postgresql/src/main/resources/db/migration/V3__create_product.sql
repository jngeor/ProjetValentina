CREATE TABLE product (
    id                     UUID         PRIMARY KEY,
    sku                    VARCHAR(30)  NOT NULL,
    name                   VARCHAR(200) NOT NULL,
    description            VARCHAR(500),
    category_id            UUID         NOT NULL CONSTRAINT product_category_id_fk REFERENCES category (id),
    base_unit_of_measure_id UUID        NOT NULL
        CONSTRAINT product_base_unit_of_measure_id_fk REFERENCES unit_of_measure (id),
    type                   VARCHAR(20)  NOT NULL CONSTRAINT product_type_ck CHECK (type IN ('GOOD', 'SERVICE')),
    active                 BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE UNIQUE INDEX product_sku_active_uk ON product (lower(sku)) WHERE active;
