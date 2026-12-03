package com.settlr.repository;

import com.settlr.entity.ReconciliationSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationSessionRepository
    extends JpaRepository<ReconciliationSession, UUID> {

  List<ReconciliationSession> findAllByExpiresAtBefore(Instant cutoff);
}
