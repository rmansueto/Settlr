package com.settlr.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UploadControllerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void previewReturnsHeadersAndFirstFiveRows() throws Exception {
    String csv =
        "Date,Amount,Reference,Sender,Channel\n"
            + "2026-11-01,100.00,REF-1,Ana,GCash\n"
            + "2026-11-02,200.00,REF-2,Ben,Maya\n"
            + "2026-11-03,300.00,REF-3,Cara,Bank\n"
            + "2026-11-04,400.00,REF-4,Dan,GCash\n"
            + "2026-11-05,500.00,REF-5,Eli,Maya\n"
            + "2026-11-06,600.00,REF-6,Fay,Bank\n";

    MockMultipartFile file =
        new MockMultipartFile(
            "file", "payments.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

    mockMvc
        .perform(multipart("/api/uploads/preview").file(file))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.headers.length()").value(5))
        .andExpect(jsonPath("$.headers[0]").value("Date"))
        .andExpect(jsonPath("$.rows.length()").value(5))
        .andExpect(jsonPath("$.delimiter").value(","));
  }

  @Test
  void previewRejectsNonCsvBinaryFileWithBadRequest() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "fake.csv", "text/csv", "%PDF-1.4\n\0binary".getBytes(StandardCharsets.UTF_8));

    mockMvc
        .perform(multipart("/api/uploads/preview").file(file))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_CSV"))
        .andExpect(jsonPath("$.message").isNotEmpty());
  }
}
