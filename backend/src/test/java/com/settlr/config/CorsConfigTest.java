package com.settlr.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {
      "settlr.cors.allowed-origin=https://settlr.vercel.app, http://localhost:5173",
      "settlr.cors.allowed-origin-patterns=https://settlr-*-ritters-projects-5d063b11.vercel.app"
    })
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsConfigTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void allowedOriginReceivesCorsHeader() throws Exception {
    mockMvc
        .perform(get("/api/health").header("Origin", "https://settlr.vercel.app"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "https://settlr.vercel.app"))
        .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
  }

  @Test
  void allowedOriginPatternReceivesCorsHeader() throws Exception {
    String previewOrigin = "https://settlr-abc123-ritters-projects-5d063b11.vercel.app";
    mockMvc
        .perform(get("/api/health").header("Origin", previewOrigin))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", previewOrigin))
        .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
  }

  @Test
  void disallowedOriginDoesNotReceiveCorsHeader() throws Exception {
    mockMvc
        .perform(get("/api/health").header("Origin", "https://evil.example.com"))
        .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
  }

  @Test
  void preflightOptionsToUploadsPreviewWorks() throws Exception {
    mockMvc
        .perform(
            options("/api/uploads/preview")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
        .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")));
  }
}
