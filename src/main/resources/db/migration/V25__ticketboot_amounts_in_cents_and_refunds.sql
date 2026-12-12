CREATE TABLE sale_refund (
    id                  uuid PRIMARY KEY DEFAULT sizz_uuid_v7(),
    sale_id             uuid NOT NULL UNIQUE REFERENCES sale(id),
    shift_id            uuid NOT NULL REFERENCES shift(id),
    amount              numeric(10,2) NOT NULL CHECK (amount > 0),
    cash_amount         numeric(10,2) NOT NULL DEFAULT 0 CHECK (cash_amount >= 0),
    card_amount         numeric(10,2) NOT NULL DEFAULT 0 CHECK (card_amount >= 0),
    payment_method      varchar(20) NOT NULL CHECK (payment_method IN ('CASH', 'CARD', 'MIXED')),
    created_at          timestamptz NOT NULL DEFAULT now(),
    refunded_by         uuid REFERENCES app_user(id) ON DELETE SET NULL,
    reason              varchar(500) NOT NULL,
    status              varchar(20) NOT NULL CHECK (status IN ('COMPLETED', 'PENDING_CARD')),
    CONSTRAINT chk_sale_refund_amount_split CHECK (amount = cash_amount + card_amount)
);

CREATE INDEX idx_sale_refund_shift ON sale_refund (shift_id);
