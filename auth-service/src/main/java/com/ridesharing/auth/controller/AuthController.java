package com.ridesharing.auth.controller;

import com.ridesharing.auth.dto.LoginRequest;
import com.ridesharing.auth.dto.LoginResponse;
import com.ridesharing.auth.dto.RegisterRequest;
import com.ridesharing.auth.entity.AuthUser;
import com.ridesharing.auth.service.AuthService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Validated
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@GetMapping("/test")
	public String test() {
		return "Auth Service is Running!";
	}

	@PostMapping("/register")
	public ResponseEntity<AuthUser> register(@Valid @RequestBody RegisterRequest request) {
		AuthUser user = authService.register(request);
		return ResponseEntity.ok(user);
	}

	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
		LoginResponse response = authService.login(request);
		return ResponseEntity.ok(response);
	}

	@GetMapping("/me")
	public String me(org.springframework.security.core.Authentication authentication) {

		return "Authenticated user: " + authentication.getName();
	}

	@GetMapping("/user")
	public String getUserByEmail(
			@RequestParam @NotBlank(message = "Email is required") @Email(message = "Email must be valid") String email) {

		return "User found: " + email;
	}
}