package com.miraclesoft.chatapplication.entity;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "google_drive_connections", uniqueConstraints = @UniqueConstraint(columnNames = "user_id"))
@Getter
@Setter
@NoArgsConstructor
public class GoogleDriveConnection {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false, unique = true)
	private Long userId;

	@Column(name = "google_email", nullable = false)
	private String googleEmail;

	@Column(name = "encrypted_refresh_token", nullable = false, length = 2000)
	private String encryptedRefreshToken;

	@Column(name = "granted_scopes", length = 2000)
	private String grantedScopes;

	@Column(name = "connected_at", nullable = false)
	private Instant connectedAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	public void onCreate() {
		Instant now = Instant.now();
		connectedAt = now;
		updatedAt = now;
	}

	@PreUpdate
	public void onUpdate() {
		updatedAt = Instant.now();
	}
}
