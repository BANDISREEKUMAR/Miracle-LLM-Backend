package com.miraclesoft.chatapplication.dto;

import java.time.LocalDateTime;
import java.util.List;

public record SharedConversationResponse(String title, LocalDateTime createdAt, LocalDateTime updatedAt,
		List<ChatMessageResponse> messages) {
}
