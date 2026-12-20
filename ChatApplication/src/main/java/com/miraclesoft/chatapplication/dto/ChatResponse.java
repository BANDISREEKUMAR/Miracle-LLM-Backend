package com.miraclesoft.chatapplication.dto;

public record ChatResponse(
        String question,
        String answer,
        String taskType,
        String modelUsed,
        Long conversationId
) {
}