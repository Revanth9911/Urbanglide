package com.ridesharing.user.controller;

import com.ridesharing.user.dto.UserProfileRequest;
import com.ridesharing.user.dto.UserProfileUpdateRequest;
import com.ridesharing.user.entity.UserProfile;
import com.ridesharing.user.service.UserProfileService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/users")
@Validated
public class UserProfileController {

	private final UserProfileService userProfileService;

	public UserProfileController(UserProfileService userProfileService) {
		this.userProfileService = userProfileService;
	}

	@GetMapping("/test")
	public String test() {
		return "User Service is Running!";
	}

	@PostMapping(value = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public UserProfile createProfile(
			@RequestParam @NotNull(message = "Auth user ID is required") @Positive(message = "Auth user ID must be positive") Long authUserId,
			@RequestParam @NotBlank(message = "Name is required") String name,
			@RequestParam @NotBlank(message = "Email is required") @Email(message = "Email must be valid") String email,
			@RequestParam(required = false) String phone,
			@RequestParam @NotBlank(message = "Role is required") @Pattern(regexp = "^(?i)(PASSENGER|DRIVER)$", message = "Role must be PASSENGER or DRIVER") String role,
			@RequestParam(required = false) MultipartFile profileImage) {

		return userProfileService.createProfile(authUserId, name, email, phone, role, profileImage);
	}

	@GetMapping("/profile")
	public UserProfile getMyProfile(Authentication authentication) {

		return userProfileService.getProfileByEmail(authentication.getName());
	}

	@PostMapping(
		    value = "/profile",
		    consumes = MediaType.APPLICATION_JSON_VALUE
		)
		public UserProfile createProfile(
		        @Valid @RequestBody UserProfileRequest request) {

		    if (request.getGender() == null && request.getCity() == null
		            && request.getVehicleModel() == null && request.getVehicleNumber() == null
		            && request.getBio() == null) {
		        return userProfileService.createProfile(
		            request.getAuthUserId(),
		            request.getName(),
		            request.getEmail(),
		            request.getPhone(),
		            request.getRole(),
		            null
		        );
		    }

		    return userProfileService.createProfile(
		        request.getAuthUserId(),
		        request.getName(),
		        request.getEmail(),
		        request.getPhone(),
		        request.getRole(),
		        request.getGender(),
		        request.getCity(),
		        request.getVehicleModel(),
		        request.getVehicleNumber(),
		        request.getBio(),
		        null
		    );
		}

	@PutMapping(value = "/profile", consumes = MediaType.APPLICATION_JSON_VALUE)
	public UserProfile updateMyProfileJson(Authentication authentication,
			@Valid @RequestBody UserProfileUpdateRequest request) {

		return userProfileService.updateProfileByEmail(authentication.getName(), request.getName(),
				request.getPhone(), request.getGender(), request.getCity(), request.getVehicleModel(),
				request.getVehicleNumber(), request.getBio(), null, true);
	}

	@PutMapping(value = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public UserProfile updateMyProfileMultipart(Authentication authentication,
			@RequestParam @NotBlank(message = "Name is required") String name,
			@RequestParam(required = false) String phone,
			@RequestParam(required = false) String gender,
			@RequestParam(required = false) String city,
			@RequestParam(required = false) String vehicleModel,
			@RequestParam(required = false) String vehicleNumber,
			@RequestParam(required = false) String bio,
			@RequestParam(required = false) MultipartFile profileImage) {

		return userProfileService.updateProfileByEmail(authentication.getName(), name, phone, gender, city,
				vehicleModel, vehicleNumber, bio, profileImage, true);
	}

	@GetMapping("/profile/{authUserId}")
	public UserProfile getProfile(@PathVariable @Positive(message = "Auth user ID must be positive") Long authUserId) {

		return userProfileService.getProfile(authUserId);
	}

	@GetMapping("/profile-images/{fileName:.+}")
	public ResponseEntity<Resource> getProfileImage(@PathVariable String fileName) throws IOException {

		Path uploadDirectory = userProfileService.getUploadDirectory();

		Path filePath = uploadDirectory.resolve(fileName).normalize();

		// Security protection against ../
		if (fileName.contains("..") || !filePath.startsWith(uploadDirectory)) {

			return ResponseEntity.badRequest().build();
		}

		if (!Files.exists(filePath)) {

			System.out.println("IMAGE NOT FOUND: " + filePath);

			return ResponseEntity.notFound().build();
		}

		if (!Files.isReadable(filePath)) {

			System.out.println("IMAGE NOT READABLE: " + filePath);

			return ResponseEntity.internalServerError().build();
		}

		Resource resource = new UrlResource(filePath.toUri());

		String contentType = Files.probeContentType(filePath);

		if (contentType == null) {

			String lowerName = fileName.toLowerCase();

			if (lowerName.endsWith(".png")) {

				contentType = "image/png";

			} else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {

				contentType = "image/jpeg";

			} else if (lowerName.endsWith(".webp")) {

				contentType = "image/webp";

			} else if (lowerName.endsWith(".gif")) {

				contentType = "image/gif";

			} else {

				contentType = "application/octet-stream";
			}
		}

		System.out.println("IMAGE CONTENT TYPE: " + contentType);

		System.out.println("IMAGE FOUND SUCCESSFULLY");

		System.out.println("========================================");

		return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType)).body(resource);
	}

	@GetMapping("/profile/id/{id}")
	public UserProfile getProfileById(@PathVariable Long id) {
		return userProfileService.getProfileById(id);
	}
}