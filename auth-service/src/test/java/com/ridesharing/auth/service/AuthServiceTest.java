package com.ridesharing.auth.service;

import com.ridesharing.auth.client.UserClient;
import com.ridesharing.auth.dto.LoginRequest;
import com.ridesharing.auth.dto.LoginResponse;
import com.ridesharing.auth.dto.RegisterRequest;
import com.ridesharing.auth.dto.UserProfileRequest;
import com.ridesharing.auth.entity.AuthUser;
import com.ridesharing.auth.exception.DuplicateEmailException;
import com.ridesharing.auth.exception.InvalidCredentialsException;
import com.ridesharing.auth.repository.AuthUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	@Mock
	private AuthUserRepository authUserRepository;

	@Mock
	private BCryptPasswordEncoder passwordEncoder;

	@Mock
	private JWTService jwtService;

	@Mock
	private UserClient userClient;

	@InjectMocks
	private AuthService authService;

	@Test
	@DisplayName("Should register user with normalized email, default PASSENGER role, and create user profile")
	void registerDefaultsToPassengerAndCallsUserClient() {
		RegisterRequest request = new RegisterRequest();
		request.setName("  Priya Sharma  ");
		request.setEmail("  Priya@Example.com ");
		request.setPhone("9876543210");
		request.setPassword("secret123");
		request.setRole("  ");

		when(authUserRepository.existsByEmail("priya@example.com")).thenReturn(false);
		when(passwordEncoder.encode("secret123")).thenReturn("$2a$encoded");
		when(authUserRepository.save(any(AuthUser.class))).thenAnswer(invocation -> {
			AuthUser user = invocation.getArgument(0);
			ReflectionTestUtils.setField(user, "id", 42L);
			return user;
		});

		AuthUser saved = authService.register(request);

		assertThat(saved.getId()).isEqualTo(42L);
		assertThat(saved.getName()).isEqualTo("Priya Sharma");
		assertThat(saved.getEmail()).isEqualTo("priya@example.com");
		assertThat(saved.getPassword()).isEqualTo("$2a$encoded");
		assertThat(saved.getRole()).isEqualTo("PASSENGER");

		ArgumentCaptor<UserProfileRequest> profileCaptor = ArgumentCaptor.forClass(UserProfileRequest.class);
		verify(userClient).createProfile(profileCaptor.capture());
		UserProfileRequest profileRequest = profileCaptor.getValue();
		assertThat(profileRequest.getAuthUserId()).isEqualTo(42L);
		assertThat(profileRequest.getName()).isEqualTo("Priya Sharma");
		assertThat(profileRequest.getEmail()).isEqualTo("priya@example.com");
		assertThat(profileRequest.getPhone()).isEqualTo("9876543210");
		assertThat(profileRequest.getRole()).isEqualTo("PASSENGER");
	}

	@Test
	@DisplayName("Should normalize lowercase driver role to DRIVER")
	void registerDriverRoleNormalized() {
		RegisterRequest request = new RegisterRequest();
		request.setName("Rohan Driver");
		request.setEmail("rohan@example.com");
		request.setPassword("pass1234");
		request.setRole("driver");

		when(authUserRepository.existsByEmail("rohan@example.com")).thenReturn(false);
		when(passwordEncoder.encode("pass1234")).thenReturn("$2a$driver");
		when(authUserRepository.save(any(AuthUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

		AuthUser saved = authService.register(request);
		assertThat(saved.getRole()).isEqualTo("DRIVER");
	}

	@Test
	@DisplayName("Should reject duplicate email and invalid role during registration")
	void registerRejectsDuplicateEmailAndInvalidRole() {
		RegisterRequest duplicate = new RegisterRequest();
		duplicate.setName("Existing");
		duplicate.setEmail("dup@example.com");
		duplicate.setPassword("secret123");
		when(authUserRepository.existsByEmail("dup@example.com")).thenReturn(true);

		assertThatThrownBy(() -> authService.register(duplicate))
				.isInstanceOf(DuplicateEmailException.class)
				.hasMessage("Email already registered");
		verify(userClient, never()).createProfile(any());

		RegisterRequest badRole = new RegisterRequest();
		badRole.setName("Admin");
		badRole.setEmail("admin@example.com");
		badRole.setPassword("secret123");
		badRole.setRole("ADMIN");
		when(authUserRepository.existsByEmail("admin@example.com")).thenReturn(false);

		assertThatThrownBy(() -> authService.register(badRole))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Role must be PASSENGER or DRIVER");
		verify(authUserRepository, never()).save(any());
	}

	@Test
	@DisplayName("Should reject null or malformed registration input")
	void registerRejectsMissingFields() {
		assertThatThrownBy(() -> authService.register(null)).isInstanceOf(IllegalArgumentException.class);

		RegisterRequest shortPass = new RegisterRequest();
		shortPass.setName("Test");
		shortPass.setEmail("t@example.com");
		shortPass.setPassword("123");
		assertThatThrownBy(() -> authService.register(shortPass))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("at least 6 characters");
	}

	@Test
	@DisplayName("Should login valid user and return JWT response")
	void loginSuccess() {
		LoginRequest request = new LoginRequest();
		request.setEmail("Alice@Example.com");
		request.setPassword("secret123");

		AuthUser user = new AuthUser("Alice", "alice@example.com", "$2a$hash", "DRIVER");
		when(authUserRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
		when(passwordEncoder.matches("secret123", "$2a$hash")).thenReturn(true);
		when(jwtService.generateToken("alice@example.com", "DRIVER")).thenReturn("jwt-token-123");

		LoginResponse response = authService.login(request);

		assertThat(response.getToken()).isEqualTo("jwt-token-123");
		assertThat(response.getName()).isEqualTo("Alice");
		assertThat(response.getEmail()).isEqualTo("alice@example.com");
		assertThat(response.getRole()).isEqualTo("DRIVER");
	}

	@Test
	@DisplayName("Should throw InvalidCredentialsException when email missing or password mismatches")
	void loginFailures() {
		LoginRequest request = new LoginRequest();
		request.setEmail("missing@example.com");
		request.setPassword("secret123");
		when(authUserRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> authService.login(request))
				.isInstanceOf(InvalidCredentialsException.class)
				.hasMessage("Invalid email or password");

		AuthUser user = new AuthUser("Alice", "alice@example.com", "$2a$hash", "DRIVER");
		request.setEmail("alice@example.com");
		request.setPassword("wrong");
		when(authUserRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
		when(passwordEncoder.matches("wrong", "$2a$hash")).thenReturn(false);

		assertThatThrownBy(() -> authService.login(request))
				.isInstanceOf(InvalidCredentialsException.class)
				.hasMessage("Invalid email or password");
	}
}
