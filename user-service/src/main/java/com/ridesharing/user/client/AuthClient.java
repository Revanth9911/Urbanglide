package com.ridesharing.user.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.ridesharing.user.config.FeignConfig;

@FeignClient(name = "auth-service", configuration = FeignConfig.class)
public interface AuthClient {

	@GetMapping("/api/auth/user")
	String getUserByEmail(@RequestParam("email") String email);
}