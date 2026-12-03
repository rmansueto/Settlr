package com.settlr.repository;

import com.settlr.entity.PaymentEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {

  @Query(
      "SELECT COALESCE(SUM(p.amountCentavos), 0) FROM PaymentEntity p WHERE p.session.id = :sessionId")
  long sumAmountBySessionId(@Param("sessionId") UUID sessionId);

  @Modifying
  @Query("DELETE FROM PaymentEntity p WHERE p.session.id = :sessionId")
  void deleteBySessionId(@Param("sessionId") UUID sessionId);
}
