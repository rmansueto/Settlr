package com.settlr.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "reconciliation_session")
public class ReconciliationSession {

  @Id
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(name = "id", length = 36, nullable = false)
  private UUID id;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", length = 32, nullable = false)
  private SessionStatus status;

  @Column(name = "payment_count", nullable = false)
  private int paymentCount;

  @Column(name = "order_count", nullable = false)
  private int orderCount;

  protected ReconciliationSession() {}

  public ReconciliationSession(
      UUID id,
      Instant createdAt,
      Instant expiresAt,
      SessionStatus status,
      int paymentCount,
      int orderCount) {
    this.id = id;
    this.createdAt = createdAt;
    this.expiresAt = expiresAt;
    this.status = status;
    this.paymentCount = paymentCount;
    this.orderCount = orderCount;
  }

  public UUID getId() {
    return id;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public SessionStatus getStatus() {
    return status;
  }

  public void setStatus(SessionStatus status) {
    this.status = status;
  }

  public int getPaymentCount() {
    return paymentCount;
  }

  public int getOrderCount() {
    return orderCount;
  }
}
