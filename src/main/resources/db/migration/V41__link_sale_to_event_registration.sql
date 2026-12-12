-- Una venta de taquilla puede ser el pago de una inscripción a evento
alter table sale add column participant_id uuid references participant(id);

-- Un solo pago vigente por inscripción; si la venta se cancela se puede volver a cobrar
create unique index uq_sale_participant_paid on sale (participant_id) where status = 'COMPLETED';
