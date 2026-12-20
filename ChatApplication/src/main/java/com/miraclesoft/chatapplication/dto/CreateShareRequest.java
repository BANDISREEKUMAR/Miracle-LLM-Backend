package com.miraclesoft.chatapplication.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record CreateShareRequest(
		@Min(value = 1, message = "Expiration must be 1, 7 or 30 days") @Max(value = 30, message = "Expiration must be 1, 7 or 30 days") Integer expirationDays
) {
}
