package com.dayora.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI / Swagger UI metadata (E00-06). Swagger UI is served at /swagger-ui.html in the dev profile. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI dayoraOpenApi() {
        return new OpenAPI()
                .info(new Info().title("DayOra API").version("v1")
                        .description("Smart Personal Life Management System - REST API"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
