package com.settlr.repository;

import com.settlr.entity.MatchResultEntity;
import com.settlr.matching.MatchStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchResultRepository extends JpaRepository<MatchResultEntity, Long> {

  @EntityGraph(attributePaths = {"payment", "orderRecord"})
  Page<MatchResultEntity> findAllBySessionId(UUID sessionId, Pageable pageable);

  @EntityGraph(attributePaths = {"payment", "orderRecord"})
  Page<MatchResultEntity> findAllBySessionIdAndStatus(
      UUID sessionId, MatchStatus status, Pageable pageable);

  @EntityGraph(attributePaths = {"payment", "orderRecord"})
  List<MatchResultEntity> findAllBySessionIdAndStatusNotAndResolvedFalseOrderByIdAsc(
      UUID sessionId, MatchStatus status);

  long countBySessionIdAndStatus(UUID sessionId, MatchStatus status);

  long countBySessionIdAndResolvedTrue(UUID sessionId);

  long countBySessionIdAndStatusNotAndResolvedFalse(UUID sessionId, MatchStatus status);

  @Query(
      "SELECT COALESCE(SUM(m.payment.amountCentavos), 0) FROM MatchResultEntity m "
          + "WHERE m.session.id = :sessionId AND m.status = :status AND m.payment IS NOT NULL")
  long sumMatchedPaymentAmount(
      @Param("sessionId") UUID sessionId, @Param("status") MatchStatus status);

  @Modifying
  @Query("DELETE FROM MatchResultEntity m WHERE m.session.id = :sessionId")
  void deleteBySessionId(@Param("sessionId") UUID sessionId);
}
