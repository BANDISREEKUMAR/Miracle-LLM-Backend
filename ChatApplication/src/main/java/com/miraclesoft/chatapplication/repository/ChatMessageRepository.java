package com.miraclesoft.chatapplication.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.miraclesoft.chatapplication.entity.ChatConversation;
import com.miraclesoft.chatapplication.entity.ChatMessage;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

	List<ChatMessage> findAllByConversationOrderByCreatedAtAsc(ChatConversation conversation);

	long deleteAllByConversation(ChatConversation conversation);
}
