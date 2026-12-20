package com.miraclesoft.chatapplication.dto;

import java.time.LocalDateTime;

import com.miraclesoft.chatapplication.ai.AIModelPreference;

public record ChatMessageResponse(Long id, String question, String answer, String taskType,
		AIModelPreference modelPreference, String modelUsed, LocalDateTime createdAt) {
}