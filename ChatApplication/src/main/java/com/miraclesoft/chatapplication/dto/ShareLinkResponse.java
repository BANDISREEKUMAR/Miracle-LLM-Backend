package com.miraclesoft.chatapplication.dto;

import java.time.LocalDateTime;

public record ShareLinkResponse(String shareUrl, LocalDateTime createdAt, LocalDateTime expiresAt) {
}
