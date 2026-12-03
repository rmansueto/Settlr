package com.settlr.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.settlr.entity.ReconciliationSession;
import com.settlr.entity.SessionStatus;
import com.settlr.repository.ReconciliationSessionRepository;
import com.settlr.service.ReconciliationService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReconciliationControllerTest {

  private static final String MAPPING_JSON =
      """
      {
        "payments": {
          "paymentDate": "paid_at",
          "amount": "amount",
          "reference": "ref",
          "senderName": "sender",
          "channel": "channel"
        },
        "orders": {
          "orderId": "order_id",
          "orderDate": "order_date",
          "amount": "amount",
          "buyerName": "buyer",
          "expectedReference": "expected_ref"
        }
      }
      """;

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private ReconciliationSessionRepository sessionRepository;
  @Autowired private ReconciliationService reconciliationService;

  @Test
  void fullReconciliationLifecycleCreateSummarizeFilterResolveExportAndDelete() throws Exception {
    String paymentsCsv =
        "paid_at,amount,ref,sender,channel\n"
            + "2026-11-01T10:00:00Z,1000.00,TXN-1,Juan Dela Cruz,GCash\n"
            + "2026-11-01T11:00:00Z,500.00,,=EVIL_SENDER,Maya\n";

    String ordersCsv =
        "order_id,order_date,amount,buyer,expected_ref\n"
            + "ORD-1,2026-11-01T09:00:00Z,1000.00,Juan Dela Cruz,TXN-1\n"
            + "ORD-2,2026-11-01T09:30:00Z,750.00,Maria Santos,TXN-2\n";

    MockMultipartFile paymentsFile =
        new MockMultipartFile(
            "payments", "payments.csv", "text/csv", paymentsCsv.getBytes(StandardCharsets.UTF_8));
    MockMultipartFile ordersFile =
        new MockMultipartFile(
            "orders", "orders.csv", "text/csv", ordersCsv.getBytes(StandardCharsets.UTF_8));
    MockMultipartFile mappingPart =
        new MockMultipartFile(
            "mapping", "", "application/json", MAPPING_JSON.getBytes(StandardCharsets.UTF_8));

    MvcResult createResult =
        mockMvc
            .perform(
                multipart("/api/reconciliations")
                    .file(paymentsFile)
                    .file(ordersFile)
                    .file(mappingPart))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.sessionId").isNotEmpty())
            .andExpect(jsonPath("$.status").value("DONE"))
            .andExpect(jsonPath("$.paymentCount").value(2))
            .andExpect(jsonPath("$.orderCount").value(2))
            .andReturn();

    String sessionId =
        objectMapper
            .readTree(createResult.getResponse().getContentAsString())
            .get("sessionId")
            .asText();

    // Summary
    mockMvc
        .perform(get("/api/reconciliations/{id}", sessionId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.matchedCount").value(1))
        .andExpect(jsonPath("$.unpaidOrderCount").value(1))
        .andExpect(jsonPath("$.unknownPaymentCount").value(1))
        .andExpect(jsonPath("$.unresolvedExceptionCount").value(2))
        .andExpect(jsonPath("$.expectedTotalCentavos").value(175_000))
        .andExpect(jsonPath("$.receivedTotalCentavos").value(150_000));

    // Filtered results
    MvcResult unpaidResult =
        mockMvc
            .perform(
                get("/api/reconciliations/{id}/results", sessionId)
                    .param("status", "UNPAID_ORDER")
                    .param("page", "0")
                    .param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].order.orderId").value("ORD-2"))
            .andReturn();

    long unpaidResultId =
        objectMapper
            .readTree(unpaidResult.getResponse().getContentAsString())
            .get("items")
            .get(0)
            .get("id")
            .asLong();

    // Resolve the UNPAID_ORDER item
    mockMvc
        .perform(
            patch("/api/results/{id}", unpaidResultId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"resolved\":true,\"resolutionNote\":\"Buyer will pay tomorrow\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.resolved").value(true))
        .andExpect(jsonPath("$.resolutionNote").value("Buyer will pay tomorrow"));

    // Export unresolved exceptions: only UNKNOWN_PAYMENT (=EVIL_SENDER) remains, sanitized!
    MvcResult exportResult =
        mockMvc
            .perform(get("/api/reconciliations/{id}/export", sessionId))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
            .andReturn();

    String exportedCsv = exportResult.getResponse().getContentAsString();
    assertThat(exportedCsv).contains("UNKNOWN_PAYMENT");
    assertThat(exportedCsv).contains("'=EVIL_SENDER");
    assertThat(exportedCsv).doesNotContain("ORD-2");
    assertThat(exportedCsv).doesNotContain("ORD-1");

    // Delete session immediately
    mockMvc
        .perform(delete("/api/reconciliations/{id}", sessionId))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(get("/api/reconciliations/{id}", sessionId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("SESSION_NOT_FOUND"));
  }

  @Test
  void returnsBadRequestForInvalidMappingOrMissingColumn() throws Exception {
    MockMultipartFile paymentsFile =
        new MockMultipartFile(
            "payments",
            "payments.csv",
            "text/csv",
            "wrong_col,amount\n2026-11-01,100.00\n".getBytes(StandardCharsets.UTF_8));
    MockMultipartFile ordersFile =
        new MockMultipartFile(
            "orders",
            "orders.csv",
            "text/csv",
            "order_id,order_date,amount\nORD-1,2026-11-01,100.00\n"
                .getBytes(StandardCharsets.UTF_8));
    MockMultipartFile mappingPart =
        new MockMultipartFile(
            "mapping", "", "application/json", MAPPING_JSON.getBytes(StandardCharsets.UTF_8));

    mockMvc
        .perform(
            multipart("/api/reconciliations").file(paymentsFile).file(ordersFile).file(mappingPart))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_CSV"));
  }

  @Test
  void returnsNotFoundForMissingSessionAndResult() throws Exception {
    UUID randomId = UUID.randomUUID();
    mockMvc
        .perform(get("/api/reconciliations/{id}", randomId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("SESSION_NOT_FOUND"));

    mockMvc
        .perform(
            patch("/api/results/{id}", 999_999L)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"resolved\":true}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("RESULT_NOT_FOUND"));
  }

  @Test
  void purgesExpiredSessionsInCleanup() {
    UUID expiredId = UUID.randomUUID();
    Instant past = Instant.now().minus(25, ChronoUnit.HOURS);
    sessionRepository.save(
        new ReconciliationSession(
            expiredId, past, past.plus(24, ChronoUnit.HOURS), SessionStatus.DONE, 0, 0));

    int purged = reconciliationService.purgeExpiredSessions();

    assertThat(purged).isGreaterThanOrEqualTo(1);
    assertThat(sessionRepository.findById(expiredId)).isEmpty();
  }

  @Test
  void openApiDocsAreAvailable() throws Exception {
    MvcResult result = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
    JsonNode doc = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(doc.get("paths").has("/api/reconciliations")).isTrue();
  }
}
