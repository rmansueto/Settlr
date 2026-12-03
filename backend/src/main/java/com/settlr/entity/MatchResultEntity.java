package com.settlr.entity;

import com.settlr.matching.MatchStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "match_result")
public class MatchResultEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "session_id", nullable = false)
  private ReconciliationSession session;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "payment_id")
  private PaymentEntity payment;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "order_record_id")
  private OrderRecordEntity orderRecord;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", length = 32, nullable = false)
  private MatchStatus status;

  @Column(name = "confidence", precision = 3, scale = 2, nullable = false)
  private BigDecimal confidence;

  @Column(name = "reason", columnDefinition = "TEXT", nullable = false)
  private String reason;

  @Column(name = "resolved", nullable = false)
  private boolean resolved;

  @Column(name = "resolution_note", columnDefinition = "TEXT")
  private String resolutionNote;

  protected MatchResultEntity() {}

  public MatchResultEntity(
      ReconciliationSession session,
      PaymentEntity payment,
      OrderRecordEntity orderRecord,
      MatchStatus status,
      BigDecimal confidence,
      String reason) {
    this.session = session;
    this.payment = payment;
    this.orderRecord = orderRecord;
    this.status = status;
    this.confidence = confidence;
    this.reason = reason;
    this.resolved = false;
  }

  public Long getId() {
    return id;
  }

  public ReconciliationSession getSession() {
    return session;
  }

  public PaymentEntity getPayment() {
    return payment;
  }

  public OrderRecordEntity getOrderRecord() {
    return orderRecord;
  }

  public MatchStatus getStatus() {
    return status;
  }

  public BigDecimal getConfidence() {
    return confidence;
  }

  public String getReason() {
    return reason;
  }

  public boolean isResolved() {
    return resolved;
  }

  public void setResolved(boolean resolved) {
    this.resolved = resolved;
  }

  public String getResolutionNote() {
    return resolutionNote;
  }

  public void setResolutionNote(String resolutionNote) {
    this.resolutionNote = resolutionNote;
  }
}
