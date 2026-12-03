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
@Table(name = "order_record")
public class OrderRecordEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "session_id", nullable = false)
  private ReconciliationSession session;

  @Column(name = "row_number", nullable = false)
  private int rowNumber;

  @Column(name = "order_id", length = 255, nullable = false)
  private String orderId;

  @Column(name = "order_date", nullable = false)
  private Instant orderDate;

  @Column(name = "amount_centavos", nullable = false)
  private long amountCentavos;

  @Column(name = "buyer_name", length = 255)
  private String buyerName;

  @Column(name = "expected_reference", length = 255)
  private String expectedReference;

  protected OrderRecordEntity() {}

  public OrderRecordEntity(
      ReconciliationSession session,
      int rowNumber,
      String orderId,
      Instant orderDate,
      long amountCentavos,
      String buyerName,
      String expectedReference) {
    this.session = session;
    this.rowNumber = rowNumber;
    this.orderId = orderId;
    this.orderDate = orderDate;
    this.amountCentavos = amountCentavos;
    this.buyerName = buyerName;
    this.expectedReference = expectedReference;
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

  public String getOrderId() {
    return orderId;
  }

  public Instant getOrderDate() {
    return orderDate;
  }

  public long getAmountCentavos() {
    return amountCentavos;
  }

  public String getBuyerName() {
    return buyerName;
  }

  public String getExpectedReference() {
    return expectedReference;
  }
}
