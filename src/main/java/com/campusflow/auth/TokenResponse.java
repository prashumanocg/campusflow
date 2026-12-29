package com.campusflow.auth;

record TokenResponse(String accessToken, long expiresInSeconds) {
}
