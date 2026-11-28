package com.ridesharing.ride.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader =
                request.getHeader("Authorization");

        System.out.println("========================================");
        System.out.println(
                "REQUEST: " +
                request.getMethod() +
                " " +
                request.getRequestURI()
        );

        System.out.println(
                "Authorization header present: " +
                (authHeader != null)
        );


        if (authHeader == null ||
                !authHeader.startsWith("Bearer ")) {

            System.out.println(
                    "NO BEARER TOKEN RECEIVED"
            );

            filterChain.doFilter(request, response);
            return;
        }

        String token =
                authHeader.substring(7).trim();

        System.out.println(
                "Bearer token received"
        );

        try {
            if (!jwtService.isTokenValid(token)) {

                System.out.println(
                        "JWT INVALID OR EXPIRED"
                );

                filterChain.doFilter(request, response);
                return;
            }

            System.out.println(
                    "JWT VALID"
            );
            String email =
                    jwtService.extractEmail(token);

            System.out.println(
                    "JWT EMAIL: " + email
            );
            var claims =
                    jwtService.extractClaims(token);

            String role =
                    claims.get("role", String.class);

            System.out.println(
                    "JWT ROLE: " + role
            );

            if (role == null || role.isBlank()) {

                System.out.println(
                        "JWT HAS NO ROLE"
                );

                filterChain.doFilter(request, response);
                return;
            }
            String authorityName;

            if (role.startsWith("ROLE_")) {
                authorityName = role;
            } else {
                authorityName = "ROLE_" + role;
            }

            System.out.println(
                    "AUTHORITY: " +
                    authorityName
            );

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            email,
                            null,
                            List.of(
                                    new SimpleGrantedAuthority(
                                            authorityName
                                    )
                            )
                    );

            SecurityContextHolder
                    .getContext()
                    .setAuthentication(
                            authentication
                    );

            System.out.println(
                    "AUTHENTICATION SET: " +
                    SecurityContextHolder
                            .getContext()
                            .getAuthentication()
                            .getName()
            );

            System.out.println(
                    "AUTHORITIES: " +
                    SecurityContextHolder
                            .getContext()
                            .getAuthentication()
                            .getAuthorities()
            );

        } catch (Exception e) {

            System.out.println(
                    "JWT FILTER ERROR: " +
                    e.getClass().getSimpleName()
            );

            System.out.println(
                    "MESSAGE: " +
                    e.getMessage()
            );
        }

        System.out.println("========================================");

        filterChain.doFilter(request, response);
    }
}