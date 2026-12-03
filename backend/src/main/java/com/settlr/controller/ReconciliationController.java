package com.settlr.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.settlr.dto.CreateReconciliationResponse;
import com.settlr.dto.MatchResultDto;
import com.settlr.dto.MatchingSettingsRequest;
import com.settlr.dto.PagedResultsResponse;
import com.settlr.dto.ReconciliationMappingRequest;
import com.settlr.dto.ReconciliationSummaryResponse;
import com.settlr.dto.ResolveResultRequest;
import com.settlr.matching.MatchStatus;
import com.settlr.service.ReconciliationService;
import com.settlr.service.UploadRateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class ReconciliationController {

  private final ReconciliationService reconciliationService;
  private final UploadRateLimiter rateLimiter;
  private final ObjectMapper objectMapper;
  private final Validator validator;

  public ReconciliationController(
      ReconciliationService reconciliationService,
      UploadRateLimiter rateLimiter,
      ObjectMapper objectMapper,
      Validator validator) {
    this.reconciliationService = reconciliationService;
    this.rateLimiter = rateLimiter;
    this.objectMapper = objectMapper;
    this.validator = validator;
  }

  @Operation(summary = "Create a reconciliation session and run matching")
  @PostMapping(value = "/reconciliations", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<CreateReconciliationResponse> create(
      @RequestPart("payments") MultipartFile payments,
      @RequestPart("orders") MultipartFile orders,
      @RequestPart("mapping") String mappingJson,
      @RequestPart(value = "settings", required = false) String settingsJson,
      HttpServletRequest request) {
    rateLimiter.checkAllowed(UploadController.resolveClientIp(request));

    ReconciliationMappingRequest mapping =
        parseAndValidate(mappingJson, ReconciliationMappingRequest.class, "mapping");
    MatchingSettingsRequest settings =
        (settingsJson == null || settingsJson.isBlank())
            ? null
            : parseAndValidate(settingsJson, MatchingSettingsRequest.class, "settings");

    CreateReconciliationResponse response =
        reconciliationService.createSession(payments, orders, mapping, settings);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @Operation(summary = "Get session summary counts and money totals")
  @GetMapping("/reconciliations/{id}")
  public ReconciliationSummaryResponse getSummary(@PathVariable UUID id) {
    return reconciliationService.getSummary(id);
  }

  @Operation(summary = "Get paged reconciliation results with optional status filter")
  @GetMapping("/reconciliations/{id}/results")
  public PagedResultsResponse getResults(
      @PathVariable UUID id,
      @RequestParam(required = false) MatchStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "id") String sort,
      @RequestParam(defaultValue = "asc") String dir) {
    return reconciliationService.getResults(id, status, page, size, sort, dir);
  }

  @Operation(summary = "Mark a reconciliation result resolved and add a note")
  @PatchMapping("/results/{id}")
  public MatchResultDto resolveResult(
      @PathVariable Long id, @Valid @RequestBody ResolveResultRequest request) {
    return reconciliationService.resolveResult(id, request);
  }

  @Operation(summary = "Export unresolved exceptions as sanitized CSV")
  @GetMapping("/reconciliations/{id}/export")
  public ResponseEntity<byte[]> exportExceptions(@PathVariable UUID id) {
    String csv = reconciliationService.exportUnresolvedExceptions(id);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"exceptions-" + id + ".csv\"")
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(csv.getBytes(StandardCharsets.UTF_8));
  }

  @Operation(summary = "Delete a reconciliation session and all of its data immediately")
  @DeleteMapping("/reconciliations/{id}")
  public ResponseEntity<Void> deleteSession(@PathVariable UUID id) {
    reconciliationService.deleteSession(id);
    return ResponseEntity.noContent().build();
  }

  private <T> T parseAndValidate(String json, Class<T> targetType, String partName) {
    if (json == null || json.isBlank()) {
      throw new IllegalArgumentException(partName + " JSON is required");
    }
    final T parsed;
    try {
      parsed = objectMapper.readValue(json, targetType);
    } catch (JsonProcessingException ex) {
      throw new IllegalArgumentException(
          "Invalid " + partName + " JSON: " + ex.getOriginalMessage());
    }
    Set<ConstraintViolation<T>> violations = validator.validate(parsed);
    if (!violations.isEmpty()) {
      ConstraintViolation<T> first = violations.iterator().next();
      throw new IllegalArgumentException(first.getPropertyPath() + ": " + first.getMessage());
    }
    return parsed;
  }
}
