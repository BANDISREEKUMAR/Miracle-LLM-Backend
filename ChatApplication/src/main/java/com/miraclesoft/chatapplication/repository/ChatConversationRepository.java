package com.miraclesoft.chatapplication.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.miraclesoft.chatapplication.entity.ChatConversation;
import com.miraclesoft.chatapplication.entity.User;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, Long> {

	List<ChatConversation> findAllByUserOrderByUpdatedAtDesc(User user);

	Optional<ChatConversation> findByIdAndUser(Long id, User user);
}