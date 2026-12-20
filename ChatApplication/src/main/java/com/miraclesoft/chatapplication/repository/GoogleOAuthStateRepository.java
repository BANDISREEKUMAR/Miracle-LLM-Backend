package com.miraclesoft.chatapplication.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.miraclesoft.chatapplication.entity.GoogleOAuthState;

public interface GoogleOAuthStateRepository extends JpaRepository<GoogleOAuthState, Long> {

	Optional<GoogleOAuthState> findByStateHash(String stateHash);

	void deleteByExpiresAtBefore(java.time.Instant time);
}
