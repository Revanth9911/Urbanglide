package com.ridesharing.ride.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

@Configuration
public class FeignClientConfig {

	@Bean
	public RequestInterceptor requestInterceptor() {

		return requestTemplate -> {

			ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder
					.getRequestAttributes();

			if (attributes == null) {
				return;
			}

			HttpServletRequest request = attributes.getRequest();

			String authorization = request.getHeader("Authorization");

			if (authorization != null && authorization.startsWith("Bearer ")) {

				requestTemplate.header("Authorization", authorization);
			}
		};
	}
}