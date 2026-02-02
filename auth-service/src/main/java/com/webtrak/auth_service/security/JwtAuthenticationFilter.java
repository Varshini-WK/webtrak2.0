package com.webtrak.auth_service.security;

import com.webtrak.auth_service.service.TokenBlacklistService;
import com.webtrak.auth_service.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * JWT Authentication Filter
 * Extracts JWT token from Authorization header and sets Spring Security authentication
 * Also checks token blacklist before validating
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final TokenBlacklistService tokenBlacklistService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        
        // Log ALL requests to signup endpoint for debugging
        if (request.getRequestURI().contains("/signup")) {
            log.info("=== SIGNUP REQUEST DEBUG ===");
            log.info("Request URI: {}", request.getRequestURI());
            log.info("Request Method: {}", request.getMethod());
            log.info("Authorization header present: {}", authHeader != null);
            if (authHeader != null) {
                log.info("Authorization header starts with 'Bearer ': {}", authHeader.startsWith("Bearer "));
                if (authHeader.startsWith("Bearer ")) {
                    String token = authHeader.substring(7);
                    log.info("Token length: {}", token.length());
                    log.info("Token preview: {}...", token.substring(0, Math.min(20, token.length())));
                }
            }
        }

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            try {
                String token = authHeader.substring(7);

                // Check if token is blacklisted (logged out)
                if (tokenBlacklistService.isTokenBlacklisted(token)) {
                    log.warn("Blacklisted token detected - user has logged out");
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }

                // Validate token
                if (jwtUtil.validateToken(token)) {
                    // Extract user information from token
                    String email = jwtUtil.getEmailFromToken(token);
                    Long userId = jwtUtil.getUserIdFromToken(token);
                    String rolesStr = jwtUtil.getRolesFromToken(token);

                    log.debug("Extracted roles from token: '{}'", rolesStr);

                    // Convert roles string to authorities
                    List<SimpleGrantedAuthority> authorities = Arrays.stream(rolesStr.split(","))
                            .map(String::trim)
                            .filter(role -> !role.isEmpty())
                            .map(role -> new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()))
                            .collect(Collectors.toList());

                    log.debug("Created authorities: {}", authorities.stream()
                            .map(a -> a.getAuthority())
                            .collect(Collectors.joining(", ")));

                    // Create authentication token
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(email, null, authorities);

                    // Set additional details
                    authentication.setDetails(userId);

                    // Set authentication in SecurityContext
                    SecurityContextHolder.getContext().setAuthentication(authentication);

                    log.info("JWT token validated for user: {} with roles: {}", email, rolesStr);
                    log.info("Authentication set with {} authorities: {}", 
                            authorities.size(), 
                            authorities.stream().map(a -> a.getAuthority()).collect(Collectors.joining(", ")));
                    
                    // Verify authentication is set
                    if (request.getRequestURI().contains("/signup")) {
                        var context = SecurityContextHolder.getContext();
                        var auth = context.getAuthentication();
                        if (auth != null) {
                            log.info("SecurityContext has authentication: {}, authorities: {}", 
                                    auth.getName(), 
                                    auth.getAuthorities());
                        } else {
                            log.error("SecurityContext authentication is NULL after setting!");
                        }
                    }
                } else {
                    log.warn("Invalid JWT token");
                    if (request.getRequestURI().contains("/signup")) {
                        log.error("Token validation FAILED for signup request!");
                    }
                }
            } catch (Exception e) {
                log.error("Error processing JWT token: {}", e.getMessage(), e);
                SecurityContextHolder.clearContext();
                if (request.getRequestURI().contains("/signup")) {
                    log.error("Exception in JWT filter for signup request: {}", e.getClass().getSimpleName());
                }
            }
        } else {
            // No Authorization header or doesn't start with Bearer
            if (request.getRequestURI().contains("/signup")) {
                log.warn("Signup request without valid Authorization header!");
            }
        }

        // Log SecurityContext state before filter chain continues
        if (request.getRequestURI().contains("/signup")) {
            var context = SecurityContextHolder.getContext();
            var auth = context.getAuthentication();
            if (auth != null) {
                log.info("SecurityContext BEFORE filter chain: authenticated={}, authorities={}", 
                        auth.isAuthenticated(), auth.getAuthorities());
            } else {
                log.warn("SecurityContext BEFORE filter chain: NO AUTHENTICATION (this will cause 403)");
            }
        }

        filterChain.doFilter(request, response);
    }
}

