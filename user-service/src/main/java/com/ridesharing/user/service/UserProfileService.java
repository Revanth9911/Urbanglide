package com.ridesharing.user.service;

import com.ridesharing.user.entity.UserProfile;
import com.ridesharing.user.exception.DuplicateProfileException;
import com.ridesharing.user.exception.InvalidProfileDataException;
import com.ridesharing.user.exception.ProfileNotFoundException;
import com.ridesharing.user.repository.UserProfileRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class UserProfileService {

	private final UserProfileRepository repository;

	private final Path uploadDirectory;

	public UserProfileService(UserProfileRepository repository) {
		this(repository, "uploads/profile-images");
	}

	@Autowired
	public UserProfileService(UserProfileRepository repository,
			@Value("${app.upload.dir:uploads/profile-images}") String uploadDir) {

		this.repository = repository;
		this.uploadDirectory = Paths.get(uploadDir).toAbsolutePath().normalize();

		try {

			Files.createDirectories(uploadDirectory);

		} catch (IOException e) {

			throw new RuntimeException("Could not create profile image directory", e);
		}
	}

	public Path getUploadDirectory() {
		return uploadDirectory;
	}

	public UserProfile createProfile(Long authUserId, String name, String email, String phone, String role,
			MultipartFile profileImage) {
		return createProfile(authUserId, name, email, phone, role, null, null, null, null, null, profileImage);
	}

	public UserProfile createProfile(Long authUserId, String name, String email, String phone, String role,
			String gender, String city, String vehicleModel, String vehicleNumber, String bio,
			MultipartFile profileImage) {

		if (authUserId == null || authUserId <= 0) {
			throw new InvalidProfileDataException("Valid authUserId is required");
		}
		if (name == null || name.isBlank()) {
			throw new InvalidProfileDataException("Name is required");
		}
		if (email == null || email.isBlank()) {
			throw new InvalidProfileDataException("Email is required");
		}
		if (role == null || role.isBlank()) {
			throw new InvalidProfileDataException("Role is required");
		}

		String normalizedRole = role.trim().toUpperCase();
		if (!"PASSENGER".equals(normalizedRole) && !"DRIVER".equals(normalizedRole)) {
			throw new InvalidProfileDataException("Role must be PASSENGER or DRIVER");
		}

		String normalizedEmail = email.trim().toLowerCase();

		if (repository.existsByAuthUserId(authUserId)) {

			throw new DuplicateProfileException("Profile already exists");
		}
		if (repository.existsByEmail(normalizedEmail)) {
			throw new DuplicateProfileException("Profile email already exists");
		}

		UserProfile profile = new UserProfile();

		profile.setAuthUserId(authUserId);
		profile.setName(name.trim());
		profile.setEmail(normalizedEmail);
		profile.setPhone(phone);
		profile.setRole(normalizedRole);
		profile.setGender(gender);
		profile.setCity(city);
		profile.setVehicleModel(vehicleModel);
		profile.setVehicleNumber(vehicleNumber);
		profile.setBio(bio);

		profile.setRating(5.0);

		if (profileImage != null && !profileImage.isEmpty()) {

			String imageFileName = saveProfileImage(profileImage);

			profile.setProfileImage(imageFileName);
		}

		return repository.save(profile);
	}

	public UserProfile getProfile(Long authUserId) {

		return repository.findByAuthUserId(authUserId)
				.orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
	}

	public UserProfile getProfileByEmail(String email) {

		return repository.findByEmail(email)
				.orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
	}

	public UserProfile updateProfile(Long authUserId, String name, String phone, MultipartFile profileImage) {
		if (name == null || name.isBlank()) {
			throw new InvalidProfileDataException("Name is required");
		}

		UserProfile profile = getProfile(authUserId);

		profile.setName(name.trim());
		profile.setPhone(phone);

		if (profileImage != null && !profileImage.isEmpty()) {

			deleteOldImage(profile.getProfileImage());

			String newImage = saveProfileImage(profileImage);

			profile.setProfileImage(newImage);
		}

		return repository.save(profile);
	}

	public UserProfile updateProfileByEmail(String email, String name, String phone, MultipartFile profileImage) {
		return updateProfileByEmail(email, name, phone, null, null, null, null, null, profileImage, false);
	}

	public UserProfile updateProfileByEmail(String email, String name, String phone, String gender, String city,
			String vehicleModel, String vehicleNumber, String bio, MultipartFile profileImage, boolean updateDetails) {
		if (name == null || name.isBlank()) {
			throw new InvalidProfileDataException("Name is required");
		}

		UserProfile profile = repository.findByEmail(email)
				.orElseThrow(() -> new ProfileNotFoundException("Profile not found"));

		profile.setName(name.trim());
		profile.setPhone(phone);
		if (updateDetails) {
			profile.setGender(gender);
			profile.setCity(city);
			profile.setVehicleModel(vehicleModel);
			profile.setVehicleNumber(vehicleNumber);
			profile.setBio(bio);
		}

		if (profileImage != null && !profileImage.isEmpty()) {

			deleteOldImage(profile.getProfileImage());

			String newImage = saveProfileImage(profileImage);

			profile.setProfileImage(newImage);
		}

		return repository.save(profile);
	}

	private String saveProfileImage(MultipartFile file) {

		if (file == null || file.isEmpty()) {

			return null;
		}

		String contentType = file.getContentType();

		if (contentType == null || !contentType.startsWith("image/")) {

			throw new InvalidProfileDataException("Only image files are allowed");
		}

		String originalName = file.getOriginalFilename();

		String extension = "";

		if (originalName != null && originalName.contains(".")) {

			extension = originalName.substring(originalName.lastIndexOf("."));
		}

		String fileName = UUID.randomUUID() + extension.toLowerCase();

		Path destination = uploadDirectory.resolve(fileName);

		try {

			Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);

			return fileName;

		} catch (IOException e) {

			throw new RuntimeException("Failed to save profile image", e);
		}
	}

	private void deleteOldImage(String fileName) {

		if (fileName == null || fileName.isBlank()) {

			return;
		}

		try {

			Path oldFile = uploadDirectory.resolve(fileName);

			Files.deleteIfExists(oldFile);

		} catch (IOException e) {

			System.out.println("Could not delete old profile image: " + e.getMessage());
		}
	}

	public UserProfile getProfileById(Long id) {
		return repository.findById(id).orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
	}
}