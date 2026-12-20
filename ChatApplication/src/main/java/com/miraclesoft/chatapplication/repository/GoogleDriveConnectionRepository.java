package com.miraclesoft.chatapplication.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.miraclesoft.chatapplication.entity.GoogleDriveConnection;

public interface GoogleDriveConnectionRepository extends JpaRepository<GoogleDriveConnection, Long> {

	Optional<GoogleDriveConnection> findByUserId(Long userId);

	void deleteByUserId(Long userId);
}
