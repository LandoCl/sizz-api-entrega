ALTER TABLE tariff
    ADD COLUMN is_season_special boolean NOT NULL DEFAULT false,
    ADD COLUMN ticket_name varchar(160),
    ADD COLUMN internal_code varchar(40),
    ADD COLUMN description varchar(500),
    ADD COLUMN total_capacity integer,
    ADD COLUMN max_per_sale integer,
    ADD COLUMN sale_starts_on date,
    ADD COLUMN sale_ends_on date,
    ADD COLUMN includes_general_experiences boolean NOT NULL DEFAULT false,
    ALTER COLUMN activity_id DROP NOT NULL,
    ALTER COLUMN visitor_type_id DROP NOT NULL,
    ADD CONSTRAINT chk_tariff_sale_dates
        CHECK (sale_ends_on >= sale_starts_on),
    ADD CONSTRAINT chk_tariff_sale_limits
        CHECK ((total_capacity IS NULL OR total_capacity > 0)
            AND (max_per_sale IS NULL OR max_per_sale > 0)
            AND (total_capacity IS NULL OR max_per_sale IS NULL OR max_per_sale <= total_capacity)),
    ADD CONSTRAINT chk_tariff_season_fields
        CHECK (NOT is_season_special OR (
            ticket_name IS NOT NULL AND internal_code IS NOT NULL
            AND total_capacity IS NOT NULL AND max_per_sale IS NOT NULL
            AND sale_starts_on IS NOT NULL AND sale_ends_on IS NOT NULL AND valid_until IS NOT NULL
        )),
    ADD CONSTRAINT chk_tariff_general_scope
        CHECK (is_season_special OR (activity_id IS NOT NULL AND visitor_type_id IS NOT NULL)),
    DROP CONSTRAINT uq_tariff_validity;

CREATE UNIQUE INDEX uq_tariff_validity
    ON tariff (activity_id, visitor_type_id, valid_from)
    WHERE NOT is_season_special;

CREATE UNIQUE INDEX uq_tariff_internal_code
    ON tariff (upper(internal_code))
    WHERE internal_code IS NOT NULL;

ALTER TABLE sale_item
    ALTER COLUMN visitor_type_id DROP NOT NULL;

CREATE INDEX idx_sale_item_tariff_id ON sale_item (tariff_id);

ALTER TABLE reservation
    ADD COLUMN responsible_user_id uuid REFERENCES app_user(id),
    ADD COLUMN discount_letter_number varchar(100),
    ADD COLUMN discount_percentage integer,
    ADD COLUMN discount_reason varchar(500),
    ADD CONSTRAINT chk_reservation_letter_discount CHECK (
        (discount_letter_number IS NULL AND discount_percentage IS NULL AND discount_reason IS NULL)
        OR (discount_letter_number IS NOT NULL AND discount_percentage IS NOT NULL
            AND discount_percentage BETWEEN 1 AND 100 AND discount_reason IS NOT NULL)
    );
