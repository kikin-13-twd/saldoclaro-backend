-- Una sola cuenta por celular (un número no puede ser cobrador y deudor a la vez)
ALTER TABLE users DROP CONSTRAINT users_phone_role_key;
ALTER TABLE users ADD CONSTRAINT users_phone_key UNIQUE (phone);

-- Cada cobrador tiene un código de 6 dígitos; el deudor lo escribe al crear su cuenta
ALTER TABLE users ADD COLUMN collector_code VARCHAR(6);
CREATE UNIQUE INDEX uq_users_collector_code ON users(collector_code) WHERE collector_code IS NOT NULL;

-- Datos que el deudor captura al registrarse (se convierten en su ficha al verificar el OTP)
ALTER TABLE users DROP COLUMN pending_invite_code;
ALTER TABLE users ADD COLUMN pending_collector_code VARCHAR(6);
ALTER TABLE users ADD COLUMN pending_debtor_type    VARCHAR(10) CHECK (pending_debtor_type IN ('PERSON', 'STORE', 'OTHER'));
ALTER TABLE users ADD COLUMN pending_trade_name     VARCHAR(150);
ALTER TABLE users ADD COLUMN pending_address        VARCHAR(255);
ALTER TABLE users ADD COLUMN pending_notes          VARCHAR(1000);

-- El cobrador ya no da de alta deudores: no hay código de invitación por deudor
DROP INDEX idx_debtors_invite;
ALTER TABLE debtors DROP COLUMN invite_code;
CREATE UNIQUE INDEX uq_debtors_collector_user ON debtors(collector_id, user_id) WHERE user_id IS NOT NULL;
