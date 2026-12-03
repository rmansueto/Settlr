package com.settlr.service;

import com.settlr.csv.CsvExporter;
import com.settlr.csv.CsvParser;
import com.settlr.csv.CsvValidationException;
import com.settlr.dto.CreateReconciliationResponse;
import com.settlr.dto.MatchResultDto;
import com.settlr.dto.MatchingSettingsRequest;
import com.settlr.dto.OrderSummaryDto;
import com.settlr.dto.PagedResultsResponse;
import com.settlr.dto.PaymentSummaryDto;
import com.settlr.dto.ReconciliationMappingRequest;
import com.settlr.dto.ReconciliationSummaryResponse;
import com.settlr.dto.ResolveResultRequest;
import com.settlr.entity.MatchResultEntity;
import com.settlr.entity.OrderRecordEntity;
import com.settlr.entity.PaymentEntity;
import com.settlr.entity.ReconciliationSession;
import com.settlr.entity.SessionStatus;
import com.settlr.exception.SessionNotFoundException;
import com.settlr.matching.MatchResult;
import com.settlr.matching.MatchStatus;
import com.settlr.matching.MatchingConfig;
import com.settlr.matching.MatchingEngine;
import com.settlr.matching.Money;
import com.settlr.matching.Order;
import com.settlr.matching.Payment;
import com.settlr.repository.MatchResultRepository;
import com.settlr.repository.OrderRecordRepository;
import com.settlr.repository.PaymentRepository;
import com.settlr.repository.ReconciliationSessionRepository;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ReconciliationService {

  private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);
  private static final Set<String> ALLOWED_SORT_FIELDS =
      Set.of("id", "status", "confidence", "resolved");

  private final CsvParser csvParser;
  private final ReconciliationSessionRepository sessionRepository;
  private final PaymentRepository paymentRepository;
  private final OrderRecordRepository orderRecordRepository;
  private final MatchResultRepository matchResultRepository;
  private final MatchingEngine matchingEngine = new MatchingEngine();
  private final int sessionTtlHours;

  public ReconciliationService(
      CsvParser csvParser,
      ReconciliationSessionRepository sessionRepository,
      PaymentRepository paymentRepository,
      OrderRecordRepository orderRecordRepository,
      MatchResultRepository matchResultRepository,
      @Value("${settlr.session.ttl-hours:24}") int sessionTtlHours) {
    this.csvParser = csvParser;
    this.sessionRepository = sessionRepository;
    this.paymentRepository = paymentRepository;
    this.orderRecordRepository = orderRecordRepository;
    this.matchResultRepository = matchResultRepository;
    this.sessionTtlHours = sessionTtlHours;
  }

  @Transactional
  public CreateReconciliationResponse createSession(
      MultipartFile paymentsFile,
      MultipartFile ordersFile,
      ReconciliationMappingRequest mapping,
      MatchingSettingsRequest settingsRequest) {
    byte[] paymentBytes = readBytes(paymentsFile, "payments");
    byte[] orderBytes = readBytes(ordersFile, "orders");

    List<Payment> payments =
        csvParser.parsePayments(
            paymentsFile.getOriginalFilename(), paymentBytes, mapping.payments());
    List<Order> orders =
        csvParser.parseOrders(ordersFile.getOriginalFilename(), orderBytes, mapping.orders());
    MatchingConfig config =
        settingsRequest != null ? settingsRequest.toConfig() : MatchingConfig.defaults();

    Instant now = Instant.now();
    Instant expiresAt = now.plus(sessionTtlHours, ChronoUnit.HOURS);
    UUID sessionId = UUID.randomUUID();

    ReconciliationSession session =
        sessionRepository.save(
            new ReconciliationSession(
                sessionId,
                now,
                expiresAt,
                SessionStatus.PROCESSING,
                payments.size(),
                orders.size()));

    List<PaymentEntity> savedPayments =
        paymentRepository.saveAll(
            payments.stream()
                .map(
                    p ->
                        new PaymentEntity(
                            session,
                            p.rowNumber(),
                            p.paymentDate(),
                            p.amountCentavos(),
                            p.reference(),
                            p.senderName(),
                            p.channel()))
                .toList());

    List<OrderRecordEntity> savedOrders =
        orderRecordRepository.saveAll(
            orders.stream()
                .map(
                    o ->
                        new OrderRecordEntity(
                            session,
                            o.rowNumber(),
                            o.orderId(),
                            o.orderDate(),
                            o.amountCentavos(),
                            o.buyerName(),
                            o.expectedReference()))
                .toList());

    Map<Integer, PaymentEntity> paymentByRow = new HashMap<>(savedPayments.size());
    for (PaymentEntity pe : savedPayments) {
      paymentByRow.put(pe.getRowNumber(), pe);
    }
    Map<Integer, OrderRecordEntity> orderByRow = new HashMap<>(savedOrders.size());
    for (OrderRecordEntity oe : savedOrders) {
      orderByRow.put(oe.getRowNumber(), oe);
    }

    List<MatchResult> matchResults = matchingEngine.match(payments, orders, config);
    List<MatchResultEntity> resultEntities = new ArrayList<>(matchResults.size());
    for (MatchResult mr : matchResults) {
      PaymentEntity pe = mr.payment() != null ? paymentByRow.get(mr.payment().rowNumber()) : null;
      OrderRecordEntity oe = mr.order() != null ? orderByRow.get(mr.order().rowNumber()) : null;
      resultEntities.add(
          new MatchResultEntity(session, pe, oe, mr.status(), mr.confidence(), mr.reason()));
    }
    matchResultRepository.saveAll(resultEntities);

    session.setStatus(SessionStatus.DONE);
    sessionRepository.save(session);

    log.info(
        "Created reconciliation session={} payments={} orders={} results={}",
        sessionId,
        payments.size(),
        orders.size(),
        resultEntities.size());

    return new CreateReconciliationResponse(
        session.getId(),
        session.getStatus(),
        session.getCreatedAt(),
        session.getExpiresAt(),
        session.getPaymentCount(),
        session.getOrderCount());
  }

  @Transactional(readOnly = true)
  public ReconciliationSummaryResponse getSummary(UUID sessionId) {
    ReconciliationSession session = requireActiveSession(sessionId);

    long matchedCount =
        matchResultRepository.countBySessionIdAndStatus(sessionId, MatchStatus.MATCHED);
    long needsReviewCount =
        matchResultRepository.countBySessionIdAndStatus(sessionId, MatchStatus.NEEDS_REVIEW);
    long amountMismatchCount =
        matchResultRepository.countBySessionIdAndStatus(sessionId, MatchStatus.AMOUNT_MISMATCH);
    long duplicatePaymentCount =
        matchResultRepository.countBySessionIdAndStatus(sessionId, MatchStatus.DUPLICATE_PAYMENT);
    long unpaidOrderCount =
        matchResultRepository.countBySessionIdAndStatus(sessionId, MatchStatus.UNPAID_ORDER);
    long unknownPaymentCount =
        matchResultRepository.countBySessionIdAndStatus(sessionId, MatchStatus.UNKNOWN_PAYMENT);
    long resolvedCount = matchResultRepository.countBySessionIdAndResolvedTrue(sessionId);
    long unresolvedExceptionCount =
        matchResultRepository.countBySessionIdAndStatusNotAndResolvedFalse(
            sessionId, MatchStatus.MATCHED);

    long expectedTotal = orderRecordRepository.sumAmountBySessionId(sessionId);
    long receivedTotal = paymentRepository.sumAmountBySessionId(sessionId);
    long matchedTotal =
        matchResultRepository.sumMatchedPaymentAmount(sessionId, MatchStatus.MATCHED);
    long variance = receivedTotal - expectedTotal;

    return new ReconciliationSummaryResponse(
        session.getId(),
        session.getCreatedAt(),
        session.getExpiresAt(),
        session.getStatus(),
        session.getPaymentCount(),
        session.getOrderCount(),
        matchedCount,
        needsReviewCount,
        amountMismatchCount,
        duplicatePaymentCount,
        unpaidOrderCount,
        unknownPaymentCount,
        resolvedCount,
        unresolvedExceptionCount,
        expectedTotal,
        receivedTotal,
        matchedTotal,
        variance);
  }

  @Transactional(readOnly = true)
  public PagedResultsResponse getResults(
      UUID sessionId, MatchStatus status, int page, int size, String sortBy, String direction) {
    requireActiveSession(sessionId);

    int safePage = Math.max(0, page);
    int safeSize = Math.min(100, Math.max(1, size));
    String safeSort = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy)) ? sortBy : "id";
    Sort.Direction sortDirection =
        "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
    PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(sortDirection, safeSort));

    Page<MatchResultEntity> resultPage =
        status == null
            ? matchResultRepository.findAllBySessionId(sessionId, pageable)
            : matchResultRepository.findAllBySessionIdAndStatus(sessionId, status, pageable);

    List<MatchResultDto> items = resultPage.getContent().stream().map(this::toDto).toList();
    return new PagedResultsResponse(
        items,
        resultPage.getNumber(),
        resultPage.getSize(),
        resultPage.getTotalElements(),
        resultPage.getTotalPages());
  }

  @Transactional
  public MatchResultDto resolveResult(Long resultId, ResolveResultRequest request) {
    MatchResultEntity entity =
        matchResultRepository
            .findById(resultId)
            .orElseThrow(
                () -> new SessionNotFoundException("RESULT_NOT_FOUND", "Result not found"));
    requireActiveSession(entity.getSession().getId());

    entity.setResolved(Boolean.TRUE.equals(request.resolved()));
    entity.setResolutionNote(
        request.resolutionNote() != null && !request.resolutionNote().isBlank()
            ? request.resolutionNote().trim()
            : null);
    MatchResultEntity saved = matchResultRepository.save(entity);
    log.info("Updated resultId={} resolved={}", saved.getId(), saved.isResolved());
    return toDto(saved);
  }

  @Transactional(readOnly = true)
  public String exportUnresolvedExceptions(UUID sessionId) {
    requireActiveSession(sessionId);
    List<MatchResultEntity> exceptions =
        matchResultRepository.findAllBySessionIdAndStatusNotAndResolvedFalseOrderByIdAsc(
            sessionId, MatchStatus.MATCHED);

    List<String> headers =
        List.of(
            "result_id",
            "status",
            "confidence",
            "reason",
            "order_id",
            "order_date",
            "order_amount",
            "buyer_name",
            "expected_reference",
            "payment_date",
            "payment_amount",
            "payment_reference",
            "sender_name",
            "channel");

    List<List<String>> rows = new ArrayList<>(exceptions.size());
    for (MatchResultEntity item : exceptions) {
      OrderRecordEntity o = item.getOrderRecord();
      PaymentEntity p = item.getPayment();
      rows.add(
          List.of(
              String.valueOf(item.getId()),
              item.getStatus().name(),
              item.getConfidence().toPlainString(),
              item.getReason(),
              o != null ? o.getOrderId() : "",
              o != null ? o.getOrderDate().toString() : "",
              o != null ? Money.formatPhp(o.getAmountCentavos()) : "",
              o != null && o.getBuyerName() != null ? o.getBuyerName() : "",
              o != null && o.getExpectedReference() != null ? o.getExpectedReference() : "",
              p != null ? p.getPaymentDate().toString() : "",
              p != null ? Money.formatPhp(p.getAmountCentavos()) : "",
              p != null && p.getReference() != null ? p.getReference() : "",
              p != null && p.getSenderName() != null ? p.getSenderName() : "",
              p != null && p.getChannel() != null ? p.getChannel() : ""));
    }
    log.info("Exported exceptions session={} count={}", sessionId, rows.size());
    return CsvExporter.writeCsv(headers, rows);
  }

  @Transactional
  public void deleteSession(UUID sessionId) {
    ReconciliationSession session =
        sessionRepository
            .findById(sessionId)
            .orElseThrow(
                () ->
                    new SessionNotFoundException(
                        "SESSION_NOT_FOUND", "Reconciliation session not found"));
    deleteSessionCascade(session);
    log.info("Deleted reconciliation session={}", sessionId);
  }

  @Transactional
  public int purgeExpiredSessions() {
    List<ReconciliationSession> expired = sessionRepository.findAllByExpiresAtBefore(Instant.now());
    for (ReconciliationSession session : expired) {
      deleteSessionCascade(session);
    }
    return expired.size();
  }

  private void deleteSessionCascade(ReconciliationSession session) {
    UUID id = session.getId();
    matchResultRepository.deleteBySessionId(id);
    paymentRepository.deleteBySessionId(id);
    orderRecordRepository.deleteBySessionId(id);
    sessionRepository.delete(session);
  }

  private ReconciliationSession requireActiveSession(UUID sessionId) {
    ReconciliationSession session =
        sessionRepository
            .findById(sessionId)
            .orElseThrow(
                () ->
                    new SessionNotFoundException(
                        "SESSION_NOT_FOUND", "Reconciliation session not found"));
    if (session.getExpiresAt().isBefore(Instant.now())) {
      throw new SessionNotFoundException("SESSION_NOT_FOUND", "Reconciliation session has expired");
    }
    return session;
  }

  private static byte[] readBytes(MultipartFile file, String partName) {
    if (file == null || file.isEmpty()) {
      throw new CsvValidationException("Uploaded " + partName + " CSV file is empty");
    }
    if (file.getSize() > CsvParser.MAX_FILE_BYTES) {
      throw new CsvValidationException(
          "Uploaded " + partName + " file exceeds maximum allowed size of 2 MB");
    }
    try {
      return file.getBytes();
    } catch (IOException ex) {
      throw new CsvValidationException("Unable to read " + partName + " file");
    }
  }

  private MatchResultDto toDto(MatchResultEntity entity) {
    PaymentEntity p = entity.getPayment();
    OrderRecordEntity o = entity.getOrderRecord();
    PaymentSummaryDto paymentDto =
        p == null
            ? null
            : new PaymentSummaryDto(
                p.getId(),
                p.getRowNumber(),
                p.getPaymentDate(),
                p.getAmountCentavos(),
                p.getReference(),
                p.getSenderName(),
                p.getChannel());
    OrderSummaryDto orderDto =
        o == null
            ? null
            : new OrderSummaryDto(
                o.getId(),
                o.getRowNumber(),
                o.getOrderId(),
                o.getOrderDate(),
                o.getAmountCentavos(),
                o.getBuyerName(),
                o.getExpectedReference());
    return new MatchResultDto(
        entity.getId(),
        entity.getStatus(),
        entity.getConfidence(),
        entity.getReason(),
        entity.isResolved(),
        entity.getResolutionNote(),
        paymentDto,
        orderDto);
  }
}
