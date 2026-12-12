alter table event rename column cost to cost_cents;
update event set cost_cents = cost_cents * 100;
