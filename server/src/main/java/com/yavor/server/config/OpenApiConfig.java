package com.yavor.server.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI teamManagementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Team Management System API")
                        .description("REST API for team management, task tracking and collaboration")
                        .version("1.0.0"));
    }
}
