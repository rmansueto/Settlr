package com.settlr.service;

import com.settlr.exception.RateLimitExceededException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Simple in-memory per-IP sliding-window rate limiter for upload endpoints. */
@Component
public class UploadRateLimiter {

  private static final Duration WINDOW = Duration.ofMinutes(1);

  private final int maxRequestsPerMinute;
  private final ConcurrentHashMap<String, Deque<Instant>> requestTimestamps =
      new ConcurrentHashMap<>();

  public UploadRateLimiter(
      @Value("${settlr.rate-limit.uploads-per-minute:30}") int maxRequestsPerMinute) {
    this.maxRequestsPerMinute = maxRequestsPerMinute;
  }

  public void checkAllowed(String clientKey) {
    String key = (clientKey == null || clientKey.isBlank()) ? "unknown" : clientKey;
    Instant now = Instant.now();
    Instant cutoff = now.minus(WINDOW);

    Deque<Instant> timestamps =
        requestTimestamps.computeIfAbsent(key, ignored -> new ArrayDeque<>());
    synchronized (timestamps) {
      while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
        timestamps.pollFirst();
      }
      if (timestamps.size() >= maxRequestsPerMinute) {
        throw new RateLimitExceededException(
            "Too many upload requests. Please wait a minute before trying again.");
      }
      timestamps.addLast(now);
    }
  }
}
