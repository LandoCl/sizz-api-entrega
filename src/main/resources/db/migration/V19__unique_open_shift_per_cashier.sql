CREATE UNIQUE INDEX uq_shift_one_open_per_cashier
    ON shift (cashier_id)
    WHERE status = 'OPEN';