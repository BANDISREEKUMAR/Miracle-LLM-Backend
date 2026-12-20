package com.miraclesoft.chatapplication.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.miraclesoft.chatapplication.entity.SharedChat;

public interface SharedChatRepository extends JpaRepository<SharedChat, Long> {

	Optional<SharedChat> findByTokenHash(String tokenHash);

	Optional<SharedChat> findFirstByConversationIdAndRevokedAtIsNullOrderByCreatedAtDesc(Long conversationId);

	long deleteAllByConversationId(Long conversationId);
}
