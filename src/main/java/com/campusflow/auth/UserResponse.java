package com.campusflow.auth;

record UserResponse(Long id, String email, String fullName, Role role) {
}
