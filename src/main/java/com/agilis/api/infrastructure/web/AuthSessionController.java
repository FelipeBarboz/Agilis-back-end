package com.agilis.api.infrastructure.web;

import com.agilis.api.application.user.GetAuthMeUseCase;
import com.agilis.api.infrastructure.security.JwtService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@Tag(name = "Sessão e RBAC", description = "Gerenciamento de sessão via cookie HttpOnly e consulta de permissões do usuário")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthSessionController {

    public static final String ACCESS_TOKEN_COOKIE = "agilis_access_token";

    private final JwtService jwtService;
    private final GetAuthMeUseCase getAuthMeUseCase;

    public AuthSessionController(JwtService jwtService, GetAuthMeUseCase getAuthMeUseCase) {
        this.jwtService = jwtService;
        this.getAuthMeUseCase = getAuthMeUseCase;
    }

    @PostMapping("/session")
    @Operation(summary = "Valida o JWT do Supabase, grava em cookie HttpOnly e retorna o papel do usuário")
    public ResponseEntity<GetAuthMeUseCase.Output> createSession(
            @RequestBody(required = false) CreateSessionRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            HttpServletRequest httpRequest
    ) {
        String token = (request != null && request.accessToken() != null && !request.accessToken().isBlank())
                ? request.accessToken().trim()
                : (authHeader != null && authHeader.startsWith("Bearer ") ? authHeader.substring(7).trim() : null);

        if (token == null || token.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String userId;
        try {
            userId = jwtService.extractUserId(token);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        boolean isHttps = isHttpsRequest(httpRequest);
        ResponseCookie cookie = ResponseCookie.from(ACCESS_TOKEN_COOKIE, token)
                .httpOnly(true)
                .secure(isHttps)
                .sameSite(isHttps ? "None" : "Lax")
                .path("/")
                .maxAge(Duration.ofHours(24))
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(getAuthMeUseCase.execute(userId));
    }

    @PostMapping("/logout")
    @Operation(summary = "Encerra a sessão removendo o cookie HttpOnly do JWT")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        boolean isHttps = isHttpsRequest(httpRequest);
        ResponseCookie clearCookie = ResponseCookie.from(ACCESS_TOKEN_COOKIE, "")
                .httpOnly(true)
                .secure(isHttps)
                .sameSite(isHttps ? "None" : "Lax")
                .path("/")
                .maxAge(0)
                .build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearCookie.toString())
                .build();
    }

    @GetMapping("/me")
    @Operation(summary = "Retorna o ID, papel (CLIENT, PROVIDER, ADMIN) e lojas do usuário autenticado")
    public ResponseEntity<GetAuthMeUseCase.Output> me() {
        String userId = (String) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();
        return ResponseEntity.ok(getAuthMeUseCase.execute(userId));
    }

    private boolean isHttpsRequest(HttpServletRequest request) {
        String forwardedProto = request.getHeader("X-Forwarded-Proto");
        return request.isSecure() || "https".equalsIgnoreCase(forwardedProto);
    }

    @Schema(name = "CreateSessionRequest")
    public record CreateSessionRequest(String accessToken) {}
}
