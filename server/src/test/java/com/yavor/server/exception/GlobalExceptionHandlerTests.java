package com.yavor.server.exception;

import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.DuplicateResourceException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTests {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @ParameterizedTest
    @CsvSource({
            "/not-found, 404, Not Found, User not found",
            "/duplicate, 409, Conflict, Email already exists",
            "/forbidden, 403, Forbidden, Access denied",
            "/invalid, 400, Bad Request, Invalid request"
    })
    void returnsConsistentErrorsForCustomExceptions(String path, int statusCode, String error, String message) throws Exception {
        String endpoint = "/api/v1/test" + path;

        mockMvc.perform(get(endpoint))
                .andExpect(status().is(statusCode))
                .andExpect(jsonPath("$.status").value(statusCode))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.path").value(endpoint));
    }

    @Test
    void returnsFieldErrorsForInvalidRequestBody() throws Exception {
        mockMvc.perform(post("/api/v1/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").value("Name is required"));
    }

    @Test
    void returnsFieldErrorsForInvalidRequestParameter() throws Exception {
        mockMvc.perform(get("/api/v1/test/page").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.page").value("Page must be greater than zero"));
    }

    @Test
    void returnsBadRequestForMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request body"));
    }

    @Test
    void preservesHttpStatusAndAllowHeaderForUnsupportedMethod() throws Exception {
        mockMvc.perform(post("/api/v1/test/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void returnsForbiddenForSpringSecurityAccessDenied() throws Exception {
        mockMvc.perform(get("/api/v1/test/security-forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"));
    }

    @Test
    void returnsGenericMessageForUnexpectedException() throws Exception {
        mockMvc.perform(get("/api/v1/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Unexpected server error"));
    }

    @RestController
    @TestComponent
    @RequestMapping("/api/v1/test")
    static class TestController {

        @GetMapping("/not-found")
        public void notFound() {
            throw new ResourceNotFoundException("User not found");
        }

        @GetMapping("/duplicate")
        public void duplicate() {
            throw new DuplicateResourceException("Email already exists");
        }

        @GetMapping("/forbidden")
        public void forbidden() {
            throw new AccessDeniedException("Access denied");
        }

        @GetMapping("/invalid")
        public void invalid() {
            throw new InvalidRequestException("Invalid request");
        }

        @PostMapping("/validate")
        public ResponseEntity<Void> validate(@Valid @RequestBody TestRequest request) {
            return ResponseEntity.noContent().build();
        }

        @GetMapping("/page")
        public ResponseEntity<Void> page(@RequestParam @Min(value = 1, message = "Page must be greater than zero") int page) {
            return ResponseEntity.noContent().build();
        }

        @GetMapping("/security-forbidden")
        public void securityForbidden() {
            throw new org.springframework.security.access.AccessDeniedException("Access denied");
        }

        @GetMapping("/unexpected")
        public void unexpected() {
            throw new IllegalStateException("Internal details");
        }
    }

    record TestRequest(@NotBlank(message = "Name is required") String name) {}
}
