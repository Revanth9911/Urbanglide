package com.ridesharing.ride.config;

import com.ridesharing.ride.security.JwtAuthenticationFilter;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

	private final JwtAuthenticationFilter jwtAuthenticationFilter;

	public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {

		this.jwtAuthenticationFilter = jwtAuthenticationFilter;
	}

	@Bean
	public AuthenticationEntryPoint authenticationEntryPoint() {

		return (request, response, authException) -> {

			System.out.println("SECURITY 401: " + request.getMethod() + " " + request.getRequestURI());

			response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

			response.setContentType("application/json");

			response.getWriter().write("{\"error\":\"Unauthorized\",\"message\":\"Valid Bearer token is required\"}");
		};
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

		http.csrf(csrf -> csrf.disable())

				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

				.exceptionHandling(exception -> exception.authenticationEntryPoint(authenticationEntryPoint()))

				.authorizeHttpRequests(auth -> auth

						.requestMatchers("/error").permitAll()

						.requestMatchers("/api/rides/test").permitAll()

						.requestMatchers(HttpMethod.GET, "/api/rides/**").permitAll()

						.requestMatchers("/api/bookings/**").authenticated()

						.anyRequest().authenticated())

				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}
}