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

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private final AuthUserRepository authUserRepository;
	private final BCryptPasswordEncoder passwordEncoder;
	private final JWTService jwtService;
	private final UserClient userClient;

	public AuthService(AuthUserRepository authUserRepository, BCryptPasswordEncoder passwordEncoder,
			JWTService jwtService, UserClient userClient) {

		this.authUserRepository = authUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.userClient = userClient;
	}

	@Transactional
	public AuthUser register(RegisterRequest request) {
		if (request == null) {
			throw new IllegalArgumentException("Registration request is required");
		}
		if (request.getName() == null || request.getName().isBlank()) {
			throw new IllegalArgumentException("Name is required");
		}
		if (request.getEmail() == null || request.getEmail().isBlank()) {
			throw new IllegalArgumentException("Email is required");
		}
		if (request.getPassword() == null || request.getPassword().length() < 6) {
			throw new IllegalArgumentException("Password must be at least 6 characters");
		}

		String normalizedEmail = request.getEmail().trim().toLowerCase();

		if (authUserRepository.existsByEmail(normalizedEmail)) {
			throw new DuplicateEmailException("Email already registered");
		}

		AuthUser user = new AuthUser();

		user.setName(request.getName().trim());
		user.setEmail(normalizedEmail);

		user.setPassword(passwordEncoder.encode(request.getPassword()));

		String role;

		if (request.getRole() == null || request.getRole().isBlank()) {

			role = "PASSENGER";

		} else {

			role = request.getRole().trim().toUpperCase();
			if (!"PASSENGER".equals(role) && !"DRIVER".equals(role)) {
				throw new IllegalArgumentException("Role must be PASSENGER or DRIVER");
			}
		}

		user.setRole(role);

		AuthUser savedUser = // it registers auth user in Auth db and creates AuthuserId
				authUserRepository.save(user);

		UserProfileRequest profileRequest = // it creates user in user db with authuserid
				new UserProfileRequest(savedUser.getId(), savedUser.getName(), savedUser.getEmail(), request.getPhone(),
						null, savedUser.getRole(), request.getGender(), request.getCity(), request.getVehicleModel(),
						request.getVehicleNumber());

		userClient.createProfile(profileRequest);

		return savedUser;
	}

	public LoginResponse login(LoginRequest request) {
		if (request == null || request.getEmail() == null || request.getEmail().isBlank()
				|| request.getPassword() == null || request.getPassword().isBlank()) {
			throw new InvalidCredentialsException("Invalid email or password");
		}

		String normalizedEmail = request.getEmail().trim().toLowerCase();

		AuthUser user = // find user by email
				authUserRepository.findByEmail(normalizedEmail)
						.orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

		if (!passwordEncoder.matches(// checks password
				request.getPassword(), user.getPassword())) {

			throw new InvalidCredentialsException("Invalid email or password");
		}

		String token = // generates a token
				jwtService.generateToken(user.getEmail(), user.getRole());

		return new LoginResponse(token, user.getName(), user.getEmail(), user.getRole());
	}
}