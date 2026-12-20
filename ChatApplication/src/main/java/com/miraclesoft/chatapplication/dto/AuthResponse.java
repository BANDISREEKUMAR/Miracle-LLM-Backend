package com.miraclesoft.chatapplication.dto;

public record AuthResponse(String accessToken, String tokenType, UserResponse user) {
}