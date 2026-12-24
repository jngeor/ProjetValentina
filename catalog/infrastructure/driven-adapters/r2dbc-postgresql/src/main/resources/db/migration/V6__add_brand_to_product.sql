-- Brand on product (ADR 0020). The brand is optional. Two active products cannot share the same name and brand,
-- ignoring case; products without a brand cannot share a name either (NULLS NOT DISTINCT).
-- If active products with a repeated name already exist, this migration fails: fix those names first.

ALTER TABLE product
    ADD COLUMN brand_id UUID CONSTRAINT product_brand_id_fk REFERENCES brand (id);

CREATE UNIQUE INDEX product_name_brand_active_uk
    ON product (lower(name), brand_id) NULLS NOT DISTINCT
    WHERE active;
