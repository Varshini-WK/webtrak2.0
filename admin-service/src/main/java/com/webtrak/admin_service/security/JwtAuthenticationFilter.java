package com.webtrak.admin_service.security;

import com.webtrak.admin_service.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        final String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            final String jwt = authHeader.substring(7);
            final String email = jwtUtil.getEmailFromToken(jwt);
            if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                if (jwtUtil.validateToken(jwt, email)) {
                    String roles = (String) jwtUtil.getClaimFromToken(jwt, claims -> claims.get("roles"));
                    log.debug("Extracted roles from token: '{}'", roles);
                    List<SimpleGrantedAuthority> authorities = roles != null ?
                            Arrays.stream(roles.split(","))
                                    .map(String::trim)
                                    .filter(role -> !role.isEmpty())
                                    .map(role -> {
                                        // Remove ROLE_ prefix if present, then add it back
                                        // This handles both "EMPLOYEE" and "ROLE_EMPLOYEE" formats
                                        String roleName = role.toUpperCase();
                                        if (roleName.startsWith("ROLE_")) {
                                            roleName = roleName.substring(5); // Remove "ROLE_"
                                        }
                                        return new SimpleGrantedAuthority("ROLE_" + roleName);
                                    })
                                    .collect(Collectors.toList()) : List.of();
                    log.debug("Created authorities: {}", authorities.stream()
                            .map(a -> a.getAuthority())
                            .collect(Collectors.joining(", ")));
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            email, null, authorities);
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    log.debug("Authentication set for user: {} with roles: {}", email, roles);
                } else {
                    log.warn("JWT token validation failed for email: {}", email);
                }
            }
        } catch (Exception e) {
            log.error("Cannot set user authentication: {}", e.getMessage(), e);
            SecurityContextHolder.clearContext();
        }
        filterChain.doFilter(request, response);
    }
}

