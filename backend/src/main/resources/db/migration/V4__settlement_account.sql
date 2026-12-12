-- The bank's own settlement account: deposits come from it, so it is the only account allowed to go negative.
INSERT INTO accounts (account_number, owner_id, kind, title, currency, balance_minor, reserved_minor, status, version, opened_at)
VALUES ('30102810000000000001', NULL, 'SYSTEM', 'Расчётный счёт банка', 'RUB', 0, 0, 'ACTIVE', 0, CURRENT_TIMESTAMP);
