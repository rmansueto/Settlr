package com.settlr.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.settlr.exception.RateLimitExceededException;
import org.junit.jupiter.api.Test;

class UploadRateLimiterTest {

  @Test
  void blocksRequestsExceedingPerMinuteLimit() {
    UploadRateLimiter limiter = new UploadRateLimiter(2);
    limiter.checkAllowed("127.0.0.1");
    limiter.checkAllowed("127.0.0.1");

    assertThatThrownBy(() -> limiter.checkAllowed("127.0.0.1"))
        .isInstanceOf(RateLimitExceededException.class);

    // Different client IP is still allowed
    limiter.checkAllowed("10.0.0.2");
  }
}
