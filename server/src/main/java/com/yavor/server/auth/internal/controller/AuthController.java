package com.yavor.server.auth.internal.controller;

import com.yavor.server.auth.internal.dto.request.*;
import com.yavor.server.auth.internal.dto.response.AuthResponse;
import com.yavor.server.auth.internal.dto.response.CsrfResponse;
import com.yavor.server.auth.internal.service.AuthService;
import com.yavor.server.auth.internal.service.RefreshSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth & Profile")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    private static final String REFRESH_COOKIE_PATH = "/api/v1/auth";

    private final AuthService authService;
    private final RefreshSessionService refreshSessionService;
    private final boolean secureCookie;

    public AuthController(AuthService authService,RefreshSessionService refreshSessionService,@Value("${app.auth.refresh-cookie-secure}") boolean secureCookie) {
        this.authService = authService;
        this.refreshSessionService = refreshSessionService;
        this.secureCookie = secureCookie;
    }

    @Operation(summary = "Registers a new user and sends an email verification code")
    @ApiResponse(responseCode = "201", description = "Created", content = @Content)
    @PostMapping("/register")
    public ResponseEntity<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.registerUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Operation(summary = "Verifies an email address")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Operation(summary = "Requests a replacement verification code")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @PostMapping("/resend-code")
    public ResponseEntity<Void> resendCode(@Valid @RequestBody ResendVerificationCodeRequest request) {
        authService.resendVerificationCode(request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Operation(summary = "Issues the CSRF cookie and returns its request header token")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true, headers = @Header(name = "Set-Cookie", description = "CSRF cookie", schema = @Schema(type = "string")))
    @GetMapping("/csrf")
    public ResponseEntity<CsrfResponse> getCsrfToken(@Parameter(hidden = true) CsrfToken csrfToken) {
        CsrfResponse response = new CsrfResponse(csrfToken.getHeaderName(), csrfToken.getToken());

        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @Operation(
            summary = "Signs in and issues an access token and refresh cookie",
            description = "Requires the CSRF token from GET /api/v1/auth/csrf. The browser sends the XSRF-TOKEN cookie automatically.",
            parameters = @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = "CSRF token from the CSRF endpoint")
    )
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true, headers = @Header(name = "Set-Cookie", description = "Refresh session cookie", schema = @Schema(type = "string")))
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return createAuthResponse(authService.loginUser(request));
    }

    @Operation(
            summary = "Rotates the refresh cookie and issues a new access token",
            description = "Requires the CSRF token from GET /api/v1/auth/csrf. The browser sends the XSRF-TOKEN cookie automatically. A valid refresh_token cookie is required.",
            parameters = @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = "CSRF token from the CSRF endpoint")
    )
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true, headers = @Header(name = "Set-Cookie", description = "Refresh session cookie", schema = @Schema(type = "string")))
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Parameter(description = "Refresh session cookie", required = true) @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        return createAuthResponse(refreshSessionService.refresh(refreshToken));
    }

    @Operation(
            summary = "Revokes the current refresh session when present and clears the refresh cookie",
            description = "Requires the CSRF token from GET /api/v1/auth/csrf. The browser sends the XSRF-TOKEN cookie automatically.",
            parameters = @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = "CSRF token from the CSRF endpoint")
    )
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content, headers = @Header(name = "Set-Cookie", description = "Clears the refresh cookie", schema = @Schema(type = "string")))
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Parameter(description = "Optional refresh session cookie") @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        refreshSessionService.logout(refreshToken);

        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .header(HttpHeaders.SET_COOKIE, createRefreshCookie("", 0).toString())
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @Operation(summary = "Requests a password reset code by email")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.requestPasswordReset(request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Operation(summary = "Resets the password and revokes existing sessions")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private ResponseEntity<AuthResponse> createAuthResponse(RefreshSessionService.SessionTokens tokens) {
        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.SET_COOKIE, createRefreshCookie(tokens.refreshToken(), tokens.refreshExpiresIn()).toString())
                .cacheControl(CacheControl.noStore())
                .body(tokens.response());
    }

    private ResponseCookie createRefreshCookie(String value, long maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
