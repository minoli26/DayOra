package com.dayora.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.jackson.TypeNameResolver;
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

    /**
     * Several modules have a nested {@code TaskRequest} or {@code Settings}. By simple name one would replace the
     * other in the documentation, so nested types are called {@code WorkTaskService.TaskRequest} and so on.
     */
    @Bean
    ModelResolver modelResolver(ObjectMapper mapper) {
        return new ModelResolver(mapper, new TypeNameResolver() {
            @Override
            protected String getNameOfClass(Class<?> type) {
                Class<?> outer = type.getEnclosingClass();
                return outer == null ? type.getSimpleName() : getNameOfClass(outer) + "." + type.getSimpleName();
            }
        });
    }
}
