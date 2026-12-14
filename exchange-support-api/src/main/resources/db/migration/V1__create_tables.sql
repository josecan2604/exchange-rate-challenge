CREATE TABLE exchange_rate (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    from_currency VARCHAR(3)     NOT NULL,
    to_currency   VARCHAR(3)     NOT NULL,
    rate          DECIMAL(19, 6) NOT NULL,
    created_by    VARCHAR(100)   NOT NULL,
    created_at    TIMESTAMP      NOT NULL,
    updated_by    VARCHAR(100),
    updated_at    TIMESTAMP,
    CONSTRAINT uk_exchange_rate_pair UNIQUE (from_currency, to_currency)
);

CREATE TABLE exchange_operation (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id           BIGINT         NOT NULL,
    user_name         VARCHAR(200)   NOT NULL,
    amount            DECIMAL(19, 2) NOT NULL,
    from_currency     VARCHAR(3)     NOT NULL,
    to_currency       VARCHAR(3)     NOT NULL,
    exchange_rate     DECIMAL(19, 6) NOT NULL,
    converted_amount  DECIMAL(19, 2) NOT NULL,
    process_date      TIMESTAMP      NOT NULL,
    created_by        VARCHAR(100)   NOT NULL
);

-- Traza de auditoría funcional: una fila por cada caso de uso que modifica datos.
-- No tiene endpoint: se escribe dentro de la misma transacción de cada caso de uso.
CREATE TABLE audit_log (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    entity       VARCHAR(50)   NOT NULL,
    entity_id    BIGINT        NOT NULL,
    action       VARCHAR(30)   NOT NULL,
    performed_by VARCHAR(100)  NOT NULL,
    performed_at TIMESTAMP     NOT NULL,
    detail       VARCHAR(1000)
);
