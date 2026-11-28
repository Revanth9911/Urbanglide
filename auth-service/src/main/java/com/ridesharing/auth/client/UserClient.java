package com.ridesharing.auth.client;

import com.ridesharing.auth.dto.UserProfileRequest;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "user-service")
public interface UserClient {

	@PostMapping("/api/users/profile")
	void createProfile(@RequestBody UserProfileRequest request);
}