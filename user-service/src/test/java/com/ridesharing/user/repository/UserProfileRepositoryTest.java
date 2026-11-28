package com.ridesharing.user.repository;

import com.ridesharing.user.entity.UserProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class UserProfileRepositoryTest {

	@Autowired
	private UserProfileRepository repository;

	@Test
	@DisplayName("Should query UserProfile by authUserId and email and enforce unique email")
	void repositoryQueriesAndConstraints() {
		UserProfile saved = repository.saveAndFlush(
				new UserProfile(101L, "Alice", "alice@example.com", "9876543210", null, "DRIVER", 5.0));

		assertThat(saved.getId()).isNotNull();
		assertThat(repository.existsByAuthUserId(101L)).isTrue();
		assertThat(repository.existsByEmail("alice@example.com")).isTrue();
		assertThat(repository.findByAuthUserId(101L)).isPresent();
		assertThat(repository.findByEmail("alice@example.com"))
				.isPresent()
				.get()
				.extracting(UserProfile::getAuthUserId, UserProfile::getRating)
				.containsExactly(101L, 5.0);

		assertThatThrownBy(() -> repository.saveAndFlush(
				new UserProfile(102L, "Dup", "alice@example.com", "111", null, "PASSENGER", 5.0)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}
}
