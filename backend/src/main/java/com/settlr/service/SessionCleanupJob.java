package com.settlr.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SessionCleanupJob {

  private static final Logger log = LoggerFactory.getLogger(SessionCleanupJob.class);

  private final ReconciliationService reconciliationService;

  public SessionCleanupJob(ReconciliationService reconciliationService) {
    this.reconciliationService = reconciliationService;
  }

  @Scheduled(fixedDelayString = "${settlr.session.cleanup-fixed-delay-ms:900000}")
  public void cleanupExpiredSessions() {
    int deleted = reconciliationService.purgeExpiredSessions();
    if (deleted > 0) {
      log.info("Purged expired reconciliation sessions count={}", deleted);
    }
  }
}
