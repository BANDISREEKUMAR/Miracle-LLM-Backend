package com.miraclesoft.chatapplication.entity;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "google_oauth_states")
@Getter
@Setter
@NoArgsConstructor
public class GoogleOAuthState {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "state_hash", nullable = false, unique = true)
	private String stateHash;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;
}
