package com.ridesharing.auth.dto;

public class UserProfileRequest {

	private Long authUserId;
	private String name;
	private String email;
	private String phone;
	private String profileImage;
	private String role;
	private String gender;
	private String city;
	private String vehicleModel;
	private String vehicleNumber;

	public UserProfileRequest() {
	}

	public UserProfileRequest(Long authUserId, String name, String email, String phone, String profileImage,
			String role) {
		this(authUserId, name, email, phone, profileImage, role, null, null, null, null);
	}

	public UserProfileRequest(Long authUserId, String name, String email, String phone, String profileImage,
			String role, String gender, String city, String vehicleModel, String vehicleNumber) {

		this.authUserId = authUserId;
		this.name = name;
		this.email = email;
		this.phone = phone;
		this.profileImage = profileImage;
		this.role = role;
		this.gender = gender;
		this.city = city;
		this.vehicleModel = vehicleModel;
		this.vehicleNumber = vehicleNumber;
	}

	public Long getAuthUserId() {
		return authUserId;
	}

	public void setAuthUserId(Long authUserId) {
		this.authUserId = authUserId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getProfileImage() {
		return profileImage;
	}

	public void setProfileImage(String profileImage) {
		this.profileImage = profileImage;
	}

	public String getRole() {
		return role;
	}

	public void setRole(String role) {
		this.role = role;
	}

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String city) {
		this.city = city;
	}

	public String getVehicleModel() {
		return vehicleModel;
	}

	public void setVehicleModel(String vehicleModel) {
		this.vehicleModel = vehicleModel;
	}

	public String getVehicleNumber() {
		return vehicleNumber;
	}

	public void setVehicleNumber(String vehicleNumber) {
		this.vehicleNumber = vehicleNumber;
	}
}