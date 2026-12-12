-- Los importes de taquilla pasan de pesos enteros a centavos enteros,
-- igual que el costo de los eventos y lo que ya maneja el frontend.
UPDATE tariff
SET price = price * 100;

UPDATE shift
SET opening_amount = opening_amount * 100,
    closing_amount = closing_amount * 100;

UPDATE sale
SET cash_amount = cash_amount * 100,
    card_amount = card_amount * 100,
    total = total * 100;

UPDATE sale_item
SET unit_price = unit_price * 100,
    subtotal = subtotal * 100;

UPDATE sale_refund
SET amount = amount * 100,
    cash_amount = cash_amount * 100,
    card_amount = card_amount * 100;
