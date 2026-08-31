-- Configurable shipping methods. Seed matches the previous CheckoutProperties amounts
-- (standard 4.90 / express 9.90) so checkout stays regression-safe.

CREATE SEQUENCE IF NOT EXISTS delivery_option_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE delivery_option
(
    id                  BIGINT                      NOT NULL DEFAULT nextval('delivery_option_id_seq'),
    code                VARCHAR(32)                 NOT NULL,
    label               VARCHAR(255)                NOT NULL,
    amount              NUMERIC(19, 2)              NOT NULL,
    estimated_days_min  INTEGER                     NOT NULL,
    estimated_days_max  INTEGER                     NOT NULL,
    active              BOOLEAN                     NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT pk_delivery_option PRIMARY KEY (id),
    CONSTRAINT uq_delivery_option_code UNIQUE (code),
    CONSTRAINT ck_delivery_option_amount CHECK (amount >= 0),
    CONSTRAINT ck_delivery_option_days CHECK (
        estimated_days_min >= 0 AND estimated_days_max >= estimated_days_min
    )
);

INSERT INTO delivery_option (
    code, label, amount, estimated_days_min, estimated_days_max, active, created_at, updated_at
)
VALUES
    ('standard', 'Standard', 4.90, 3, 5, TRUE, NOW(), NOW()),
    ('express', 'Express', 9.90, 1, 2, TRUE, NOW(), NOW());
