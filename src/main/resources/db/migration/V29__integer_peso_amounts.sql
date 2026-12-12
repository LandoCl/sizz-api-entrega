-- Los importes de taquilla se almacenan como pesos enteros.
-- Las fracciones históricas requieren una decisión explícita antes de migrar;
-- no se redondean silenciosamente.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM tariff WHERE price <> trunc(price))
       OR EXISTS (SELECT 1 FROM event WHERE cost <> trunc(cost))
       OR EXISTS (SELECT 1 FROM shift WHERE opening_amount <> trunc(opening_amount)
                                      OR closing_amount <> trunc(closing_amount))
       OR EXISTS (SELECT 1 FROM sale WHERE cash_amount <> trunc(cash_amount)
                                      OR card_amount <> trunc(card_amount)
                                      OR total <> trunc(total))
       OR EXISTS (SELECT 1 FROM sale_item WHERE unit_price <> trunc(unit_price)
                                           OR subtotal <> trunc(subtotal))
       OR EXISTS (SELECT 1 FROM sale_refund WHERE amount <> trunc(amount)
                                              OR cash_amount <> trunc(cash_amount)
                                              OR card_amount <> trunc(card_amount)) THEN
        RAISE EXCEPTION 'V29 requiere resolver importes históricos fraccionarios antes de convertir a pesos enteros';
    END IF;
END $$;

ALTER TABLE tariff
    ALTER COLUMN price TYPE integer USING price::integer;

ALTER TABLE event
    ALTER COLUMN cost TYPE integer USING cost::integer;

ALTER TABLE shift
    ALTER COLUMN opening_amount TYPE integer USING opening_amount::integer,
    ALTER COLUMN closing_amount TYPE integer USING closing_amount::integer;

ALTER TABLE sale
    ALTER COLUMN cash_amount TYPE integer USING cash_amount::integer,
    ALTER COLUMN card_amount TYPE integer USING card_amount::integer,
    ALTER COLUMN total TYPE integer USING total::integer;

ALTER TABLE sale_item
    ALTER COLUMN unit_price TYPE integer USING unit_price::integer,
    ALTER COLUMN subtotal TYPE integer USING subtotal::integer;

ALTER TABLE sale_refund
    ALTER COLUMN amount TYPE integer USING amount::integer,
    ALTER COLUMN cash_amount TYPE integer USING cash_amount::integer,
    ALTER COLUMN card_amount TYPE integer USING card_amount::integer;
