package com.miraclesoft.chatapplication.dto;

import com.miraclesoft.chatapplication.ai.AIModelPreference;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
		@NotBlank(message = "Message cannot be empty") @Size(max = 10000, message = "Message cannot exceed 10000 characters") String message,
		AIModelPreference modelPreference, Long conversationId) {
}