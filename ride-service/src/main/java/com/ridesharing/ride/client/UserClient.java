package com.ridesharing.ride.client;

import com.ridesharing.ride.config.FeignClientConfig;
import com.ridesharing.ride.dto.UserProfileResponse;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "USER-SERVICE", configuration = FeignClientConfig.class)
public interface UserClient {

	@GetMapping("/api/users/profile/{authUserId}")
	UserProfileResponse getUserProfile(@PathVariable("authUserId") Long authUserId);

	@GetMapping("/api/users/profile")
	UserProfileResponse getMyProfile();

	@GetMapping("/api/users/profile/id/{id}")
	UserProfileResponse getUserProfileById(@PathVariable("id") Long id);
}