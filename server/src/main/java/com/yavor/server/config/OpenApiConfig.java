package com.yavor.server.config;

import com.yavor.server.admin.internal.dto.request.AdminUserFilterRequest;
import com.yavor.server.chat.internal.dto.response.ChatErrorResponse;
import com.yavor.server.chat.internal.dto.response.ChatMessageEvent;
import com.yavor.server.exception.dto.GeneralErrorResponse;
import com.yavor.server.exception.dto.ValidationErrorResponse;
import com.yavor.server.task.internal.dto.request.TaskFilterRequest;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI teamManagementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TMS API")
                        .description("REST API for team management, task tracking and collaboration")
                        .version("1.0.0"))
                .addTagsItem(new Tag().name("Auth & Profile"))
                .addTagsItem(new Tag().name("Team"))
                .addTagsItem(new Tag().name("Task"))
                .addTagsItem(new Tag().name("Chat"))
                .addTagsItem(new Tag().name("Admin"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    @Bean
    public OpenApiCustomizer additionalSchemas() {
        return openApi -> {
            Components components = openApi.getComponents();
            ModelConverters converters = ModelConverters.getInstance();

            for (Class<?> model : List.of(GeneralErrorResponse.class, ValidationErrorResponse.class,
                    TaskFilterRequest.class, AdminUserFilterRequest.class, ChatMessageEvent.class, ChatErrorResponse.class)) {
                converters.readAll(model).forEach((name, schema) -> components.getSchemas().putIfAbsent(name, schema));
            }

            components.getSchemas().get("TaskFilterRequest").setDescription("Query parameters for team and personal task lists.");
            components.getSchemas().get("AdminUserFilterRequest").setDescription("Query parameters for administrative user lists.");
            components.getSchemas().get("ChatMessageEvent").setDescription("STOMP event delivered to team chat subscribers.");
            components.getSchemas().get("ChatErrorResponse").setDescription("Private STOMP chat error response.");

            ComposedSchema errorSchema = new ComposedSchema();
            errorSchema.addAnyOfItem(new Schema<>().$ref("#/components/schemas/GeneralErrorResponse"));
            errorSchema.addAnyOfItem(new Schema<>().$ref("#/components/schemas/ValidationErrorResponse"));
            ApiResponse errorResponse = new ApiResponse()
                    .description("Error response")
                    .content(new Content().addMediaType("application/json", new MediaType().schema(errorSchema)));

            openApi.getPaths().values().stream()
                    .flatMap(path -> path.readOperations().stream())
                    .forEach(operation -> operation.getResponses().putIfAbsent("default", errorResponse));
        };
    }
}
