-- Usuarios: un celular puede tener dos cuentas (cobrador y deudor)
CREATE TABLE users (
    id                  UUID PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    phone               VARCHAR(10)  NOT NULL CHECK (phone ~ '^[0-9]{10}$'),
    role                VARCHAR(10)  NOT NULL CHECK (role IN ('COLLECTOR', 'DEBTOR')),
    pin_hash            VARCHAR(100) NOT NULL,
    verified            BOOLEAN      NOT NULL DEFAULT FALSE,
    pending_invite_code VARCHAR(6),
    otp_hash            VARCHAR(100),
    otp_expires_at      TIMESTAMPTZ,
    otp_attempts        INT          NOT NULL DEFAULT 0,
    failed_logins       INT          NOT NULL DEFAULT 0,
    locked_until        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (phone, role)
);

CREATE TABLE debtors (
    id           UUID PRIMARY KEY,
    collector_id UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_id      UUID         REFERENCES users(id) ON DELETE SET NULL,   -- cuenta del deudor, al activarla
    name         VARCHAR(150) NOT NULL,
    type         VARCHAR(10)  NOT NULL CHECK (type IN ('PERSON', 'STORE', 'OTHER')),
    trade_name   VARCHAR(150) NOT NULL DEFAULT '',
    phone        VARCHAR(10)  NOT NULL DEFAULT '' CHECK (phone = '' OR phone ~ '^[0-9]{10}$'),
    address      VARCHAR(255) NOT NULL DEFAULT '',
    notes        VARCHAR(1000) NOT NULL DEFAULT '',
    invite_code  VARCHAR(6)   NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_debtors_collector ON debtors(collector_id);
CREATE INDEX idx_debtors_user ON debtors(user_id);
CREATE INDEX idx_debtors_invite ON debtors(phone, invite_code);
CREATE UNIQUE INDEX uq_debtors_collector_phone ON debtors(collector_id, phone) WHERE phone <> '';

-- Fotos y firmas. Se suben primero y luego se ligan a un deudor, préstamo o pago.
CREATE TABLE files (
    id           UUID PRIMARY KEY,
    uploader_id  UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    kind         VARCHAR(10)  NOT NULL CHECK (kind IN ('PHOTO', 'SIGNATURE')),
    content_type VARCHAR(50)  NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    storage_path VARCHAR(255) NOT NULL,
    target_type  VARCHAR(10)  CHECK (target_type IN ('DEBTOR', 'DEBT', 'PAYMENT')),
    target_id    UUID,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_files_target ON files(target_type, target_id);
CREATE INDEX idx_files_uploader ON files(uploader_id);

CREATE TABLE debts (
    id               UUID PRIMARY KEY,
    debtor_id        UUID          NOT NULL REFERENCES debtors(id) ON DELETE CASCADE,
    concept          VARCHAR(255)  NOT NULL,
    original_amount  NUMERIC(14,2) NOT NULL CHECK (original_amount > 0),
    remaining_amount NUMERIC(14,2) NOT NULL CHECK (remaining_amount >= 0),
    due_date         TIMESTAMPTZ   NOT NULL,
    status           VARCHAR(10)   NOT NULL CHECK (status IN ('ACTIVE', 'PAID')),
    frequency        VARCHAR(10)   NOT NULL CHECK (frequency IN ('WEEKLY', 'BIWEEKLY', 'MONTHLY', 'ONCE')),
    interest_percent NUMERIC(5,2)  NOT NULL DEFAULT 0 CHECK (interest_percent BETWEEN 0 AND 100),
    notes            VARCHAR(1000) NOT NULL DEFAULT '',
    acceptance       VARCHAR(10)   NOT NULL CHECK (acceptance IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    accepted_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CHECK (remaining_amount <= original_amount)
);
CREATE INDEX idx_debts_debtor ON debts(debtor_id);

CREATE TABLE payments (
    id         UUID PRIMARY KEY,
    debtor_id  UUID          NOT NULL REFERENCES debtors(id) ON DELETE CASCADE,
    debt_id    UUID          REFERENCES debts(id) ON DELETE SET NULL,
    amount     NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    method     VARCHAR(10)   NOT NULL CHECK (method IN ('CASH', 'SPEI', 'CARD')),
    paid_at    TIMESTAMPTZ   NOT NULL,
    status     VARCHAR(10)   NOT NULL CHECK (status IN ('COMPLETED', 'PENDING', 'CANCELED')),
    note       VARCHAR(500)  NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_payments_debtor ON payments(debtor_id, paid_at DESC);
