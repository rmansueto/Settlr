package com.settlr.repository;

import com.settlr.entity.OrderRecordEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRecordRepository extends JpaRepository<OrderRecordEntity, Long> {

  @Query(
      "SELECT COALESCE(SUM(o.amountCentavos), 0) FROM OrderRecordEntity o WHERE o.session.id = :sessionId")
  long sumAmountBySessionId(@Param("sessionId") UUID sessionId);

  @Modifying
  @Query("DELETE FROM OrderRecordEntity o WHERE o.session.id = :sessionId")
  void deleteBySessionId(@Param("sessionId") UUID sessionId);
}
