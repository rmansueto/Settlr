package com.settlr.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI settlrOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("Settlr API")
                .version("0.1.0")
                .description(
                    "Payment reconciliation REST API for uploading CSV statements, running matching, resolving exceptions, and exporting reports."));
  }
}
