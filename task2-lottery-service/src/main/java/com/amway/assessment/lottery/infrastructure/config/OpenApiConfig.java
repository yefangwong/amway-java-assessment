package com.amway.assessment.lottery.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

        @Bean
        public OpenAPI lotteryOpenApi() {
                final String schemeName = "bearerAuth";
                return new OpenAPI()
                                .info(new Info()
                                                .title("Amway e-Commerce Lottery Wheel REST API")
                                                .version("v1.0.0")
                                                .description("High-concurrency, stateless, DDD + Lightweight CQRS lottery service with JWT/RBAC, atomic anti-overselling, and dynamic prize configuration."))
                                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                                .components(new Components()
                                                .addSecuritySchemes(schemeName, new SecurityScheme()
                                                                .name(schemeName)
                                                                .type(SecurityScheme.Type.HTTP)
                                                                .scheme("bearer")
                                                                .bearerFormat("JWT")));
        }
}
