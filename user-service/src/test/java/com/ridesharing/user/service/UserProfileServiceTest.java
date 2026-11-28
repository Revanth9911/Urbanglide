package com.ridesharing.user.service;

import com.ridesharing.user.entity.UserProfile;
import com.ridesharing.user.exception.DuplicateProfileException;
import com.ridesharing.user.exception.InvalidProfileDataException;
import com.ridesharing.user.exception.ProfileNotFoundException;
import com.ridesharing.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

	@Mock
	private UserProfileRepository repository;

	@TempDir
	Path tempDir;

	private UserProfileService service;

	@BeforeEach
	void setUp() {
		service = new UserProfileService(repository, tempDir.toString());
	}

	@Test
	@DisplayName("Should create profile with default 5.0 rating and persist uploaded image")
	void createProfileWithImage() {
		when(repository.existsByAuthUserId(1L)).thenReturn(false);
		when(repository.existsByEmail("alice@example.com")).thenReturn(false);
		when(repository.save(any(UserProfile.class))).thenAnswer(inv -> {
			UserProfile p = inv.getArgument(0);
			ReflectionTestUtils.setField(p, "id", 10L);
			return p;
		});

		MockMultipartFile image = new MockMultipartFile("profileImage", "avatar.png", "image/png",
				new byte[] { 1, 2, 3, 4 });

		UserProfile saved = service.createProfile(1L, "Alice", "Alice@Example.com", "+911234567890", "driver", image);

		assertThat(saved.getId()).isEqualTo(10L);
		assertThat(saved.getEmail()).isEqualTo("alice@example.com");
		assertThat(saved.getRole()).isEqualTo("DRIVER");
		assertThat(saved.getRating()).isEqualTo(5.0);
		assertThat(saved.getProfileImage()).endsWith(".png");
		assertThat(Files.exists(tempDir.resolve(saved.getProfileImage()))).isTrue();
	}

	@Test
	@DisplayName("Should reject duplicate authUserId, duplicate email, invalid role, and non-image uploads")
	void createProfileValidationFailures() {
		when(repository.existsByAuthUserId(1L)).thenReturn(true);
		assertThatThrownBy(() -> service.createProfile(1L, "Alice", "alice@example.com", null, "PASSENGER", null))
				.isInstanceOf(DuplicateProfileException.class);

		when(repository.existsByAuthUserId(2L)).thenReturn(false);
		when(repository.existsByEmail("alice@example.com")).thenReturn(true);
		assertThatThrownBy(() -> service.createProfile(2L, "Alice", "alice@example.com", null, "PASSENGER", null))
				.isInstanceOf(DuplicateProfileException.class);

		assertThatThrownBy(() -> service.createProfile(3L, "Bob", "bob@example.com", null, "ADMIN", null))
				.isInstanceOf(InvalidProfileDataException.class)
				.hasMessageContaining("PASSENGER or DRIVER");

		when(repository.existsByAuthUserId(3L)).thenReturn(false);
		when(repository.existsByEmail("bob@example.com")).thenReturn(false);
		MockMultipartFile textFile = new MockMultipartFile("profileImage", "doc.txt", "text/plain",
				"hello".getBytes());
		assertThatThrownBy(() -> service.createProfile(3L, "Bob", "bob@example.com", null, "PASSENGER", textFile))
				.isInstanceOf(InvalidProfileDataException.class)
				.hasMessage("Only image files are allowed");
	}

	@Test
	@DisplayName("Should update profile and replace old uploaded image")
	void updateProfileReplacesOldImage() throws Exception {
		Path oldFile = tempDir.resolve("old.jpg");
		Files.writeString(oldFile, "old-bytes");

		UserProfile existing = new UserProfile(5L, "Old Name", "user@example.com", "111", "old.jpg", "PASSENGER", 5.0);
		when(repository.findByAuthUserId(5L)).thenReturn(Optional.of(existing));
		when(repository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

		MockMultipartFile newImage = new MockMultipartFile("profileImage", "new.webp", "image/webp",
				new byte[] { 9, 8, 7 });
		UserProfile updated = service.updateProfile(5L, "New Name", "9998887776", newImage);

		assertThat(updated.getName()).isEqualTo("New Name");
		assertThat(updated.getPhone()).isEqualTo("9998887776");
		assertThat(updated.getProfileImage()).endsWith(".webp");
		assertThat(Files.exists(oldFile)).isFalse();
		assertThat(Files.exists(tempDir.resolve(updated.getProfileImage()))).isTrue();
	}

	@Test
	@DisplayName("Should update profile by email and throw ProfileNotFoundException when missing")
	void getAndUpdateByEmail() {
		UserProfile existing = new UserProfile(7L, "Maya", "maya@example.com", "999", null, "DRIVER", 5.0);
		when(repository.findByEmail("maya@example.com")).thenReturn(Optional.of(existing));
		when(repository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

		UserProfile updated = service.updateProfileByEmail("maya@example.com", "Maya R", "8887776665", null);
		assertThat(updated.getName()).isEqualTo("Maya R");
		verify(repository).save(existing);

		when(repository.findByAuthUserId(999L)).thenReturn(Optional.empty());
		when(repository.findById(999L)).thenReturn(Optional.empty());
		when(repository.findByEmail("none@example.com")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.getProfile(999L)).isInstanceOf(ProfileNotFoundException.class);
		assertThatThrownBy(() -> service.getProfileById(999L)).isInstanceOf(ProfileNotFoundException.class);
		assertThatThrownBy(() -> service.getProfileByEmail("none@example.com"))
				.isInstanceOf(ProfileNotFoundException.class);
	}
}
