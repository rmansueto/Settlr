package com.settlr.controller;

import com.settlr.csv.CsvParser;
import com.settlr.csv.CsvPreview;
import com.settlr.csv.CsvValidationException;
import com.settlr.service.UploadRateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {

  private final CsvParser csvParser;
  private final UploadRateLimiter rateLimiter;

  public UploadController(CsvParser csvParser, UploadRateLimiter rateLimiter) {
    this.csvParser = csvParser;
    this.rateLimiter = rateLimiter;
  }

  @Operation(summary = "Preview CSV headers and first 5 rows for column mapping")
  @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public CsvPreview preview(@RequestPart("file") MultipartFile file, HttpServletRequest request) {
    rateLimiter.checkAllowed(resolveClientIp(request));
    if (file == null || file.isEmpty()) {
      throw new CsvValidationException("CSV file is empty");
    }
    if (file.getSize() > CsvParser.MAX_FILE_BYTES) {
      throw new CsvValidationException("CSV file exceeds maximum allowed size of 2 MB");
    }
    try {
      return csvParser.preview(file.getOriginalFilename(), file.getBytes());
    } catch (IOException ex) {
      throw new CsvValidationException("Unable to read uploaded CSV file");
    }
  }

  static String resolveClientIp(HttpServletRequest request) {
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null && !forwarded.isBlank()) {
      return forwarded.split(",")[0].trim();
    }
    return request.getRemoteAddr();
  }
}
