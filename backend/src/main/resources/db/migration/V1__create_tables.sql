CREATE TABLE reconciliation_session (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    status VARCHAR(32) NOT NULL,
    payment_count INT NOT NULL,
    order_count INT NOT NULL
);

CREATE INDEX idx_reconciliation_session_expires_at
    ON reconciliation_session (expires_at);

CREATE TABLE payment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(36) NOT NULL,
    row_number INT NOT NULL,
    payment_date TIMESTAMP(6) NOT NULL,
    amount_centavos BIGINT NOT NULL,
    reference VARCHAR(255),
    sender_name VARCHAR(255),
    channel VARCHAR(100),
    CONSTRAINT fk_payment_session
        FOREIGN KEY (session_id) REFERENCES reconciliation_session (id) ON DELETE CASCADE
);

CREATE INDEX idx_payment_session_id
    ON payment (session_id);

CREATE TABLE order_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(36) NOT NULL,
    row_number INT NOT NULL,
    order_id VARCHAR(255) NOT NULL,
    order_date TIMESTAMP(6) NOT NULL,
    amount_centavos BIGINT NOT NULL,
    buyer_name VARCHAR(255),
    expected_reference VARCHAR(255),
    CONSTRAINT fk_order_record_session
        FOREIGN KEY (session_id) REFERENCES reconciliation_session (id) ON DELETE CASCADE
);

CREATE INDEX idx_order_record_session_id
    ON order_record (session_id);

CREATE TABLE match_result (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(36) NOT NULL,
    payment_id BIGINT,
    order_record_id BIGINT,
    status VARCHAR(32) NOT NULL,
    confidence DECIMAL(3, 2) NOT NULL,
    reason TEXT NOT NULL,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolution_note TEXT,
    CONSTRAINT fk_match_result_session
        FOREIGN KEY (session_id) REFERENCES reconciliation_session (id) ON DELETE CASCADE,
    CONSTRAINT fk_match_result_payment
        FOREIGN KEY (payment_id) REFERENCES payment (id) ON DELETE CASCADE,
    CONSTRAINT fk_match_result_order_record
        FOREIGN KEY (order_record_id) REFERENCES order_record (id) ON DELETE CASCADE
);

CREATE INDEX idx_match_result_session_id
    ON match_result (session_id);

CREATE INDEX idx_match_result_session_status
    ON match_result (session_id, status);
