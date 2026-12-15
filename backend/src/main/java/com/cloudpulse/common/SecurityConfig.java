package com.cloudpulse.common;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Public endpoints. The token resolver below skips them too, so an old expired
    // cookie can never block someone from logging in again.
    private static final Set<String> PUBLIC_EXACT = Set.of("/api/auth/register", "/api/auth/login");
    private static final List<String> PUBLIC_PREFIXES = List.of("/api/health", "/api/public/");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            BearerTokenResolver cookieTokenResolver,
                                            AuthenticationEntryPoint jsonEntryPoint,
                                            AccessDeniedHandler jsonDeniedHandler) throws Exception {
        http
                // CSRF protection is off because we use SameSite=Lax cookies and JSON-only APIs.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/register", "/api/auth/login",
                                "/api/health", "/api/health/**", "/api/public/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(cookieTokenResolver)
                        .authenticationEntryPoint(jsonEntryPoint)
                        .accessDeniedHandler(jsonDeniedHandler)
                        .jwt(Customizer.withDefaults()))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jsonEntryPoint)
                        .accessDeniedHandler(jsonDeniedHandler));
        return http.build();
    }

    /** Reads the token from the HTTP-only cookie instead of the Authorization header. */
    @Bean
    BearerTokenResolver cookieTokenResolver(@Value("${cloudpulse.security.cookie-name}") String cookieName) {
        return request -> {
            String path = request.getRequestURI();
            if (PUBLIC_EXACT.contains(path) || PUBLIC_PREFIXES.stream().anyMatch(path::startsWith)) {
                return null;
            }
            Cookie[] cookies = request.getCookies();
            if (cookies == null) {
                return null;
            }
            for (Cookie cookie : cookies) {
                if (cookieName.equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
            return null;
        };
    }

    @Bean
    AuthenticationEntryPoint jsonEntryPoint() {
        return (request, response, ex) ->
                writeError(response, 401, "UNAUTHORIZED", "Authentication is required");
    }

    @Bean
    AccessDeniedHandler jsonDeniedHandler() {
        return (request, response, ex) ->
                writeError(response, 403, "FORBIDDEN", "You are not allowed to do this");
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(); // SR-01: passwords are hashed, never stored as plain text
    }

    @Bean
    SecretKey jwtSecretKey(@Value("${cloudpulse.security.jwt-secret:}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            // Fail fast: never start with a missing or weak secret.
            throw new IllegalStateException("JWT_SECRET must be set and at least 32 characters long");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\",\"status\":" + status
                + ",\"error\":\"" + code + "\",\"message\":\"" + message + "\",\"details\":[]}");
    }
}
