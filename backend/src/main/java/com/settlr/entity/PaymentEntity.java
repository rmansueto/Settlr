package com.settlr.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "payment")
public class PaymentEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "session_id", nullable = false)
  private ReconciliationSession session;

  @Column(name = "row_number", nullable = false)
  private int rowNumber;

  @Column(name = "payment_date", nullable = false)
  private Instant paymentDate;

  @Column(name = "amount_centavos", nullable = false)
  private long amountCentavos;

  @Column(name = "reference", length = 255)
  private String reference;

  @Column(name = "sender_name", length = 255)
  private String senderName;

  @Column(name = "channel", length = 100)
  private String channel;

  protected PaymentEntity() {}

  public PaymentEntity(
      ReconciliationSession session,
      int rowNumber,
      Instant paymentDate,
      long amountCentavos,
      String reference,
      String senderName,
      String channel) {
    this.session = session;
    this.rowNumber = rowNumber;
    this.paymentDate = paymentDate;
    this.amountCentavos = amountCentavos;
    this.reference = reference;
    this.senderName = senderName;
    this.channel = channel;
  }

  public Long getId() {
    return id;
  }

  public ReconciliationSession getSession() {
    return session;
  }

  public int getRowNumber() {
    return rowNumber;
  }

  public Instant getPaymentDate() {
    return paymentDate;
  }

  public long getAmountCentavos() {
    return amountCentavos;
  }

  public String getReference() {
    return reference;
  }

  public String getSenderName() {
    return senderName;
  }

  public String getChannel() {
    return channel;
  }
}
