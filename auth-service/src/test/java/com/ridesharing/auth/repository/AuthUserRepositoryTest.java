package com.ridesharing.auth.repository;

import com.ridesharing.auth.entity.AuthUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class AuthUserRepositoryTest {

	@Autowired
	private AuthUserRepository repository;

	@Test
	@DisplayName("Should persist AuthUser, query by email, and enforce unique email constraint")
	void findByEmailExistsAndUniqueConstraint() {
		AuthUser saved = repository.saveAndFlush(new AuthUser("Alice", "alice@example.com", "hashed", "DRIVER"));

		assertThat(saved.getId()).isNotNull();
		assertThat(repository.existsByEmail("alice@example.com")).isTrue();
		assertThat(repository.existsByEmail("other@example.com")).isFalse();
		assertThat(repository.findByEmail("alice@example.com"))
				.isPresent()
				.get()
				.extracting(AuthUser::getName, AuthUser::getRole)
				.containsExactly("Alice", "DRIVER");

		assertThatThrownBy(() -> repository.saveAndFlush(new AuthUser("Alice 2", "alice@example.com", "hashed2", "PASSENGER")))
				.isInstanceOf(DataIntegrityViolationException.class);
	}
}
