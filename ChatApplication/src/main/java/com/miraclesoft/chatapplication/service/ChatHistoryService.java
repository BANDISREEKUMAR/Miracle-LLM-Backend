package com.miraclesoft.chatapplication.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.miraclesoft.chatapplication.dto.ChatConversationResponse;
import com.miraclesoft.chatapplication.dto.ChatMessageResponse;
import com.miraclesoft.chatapplication.entity.ChatConversation;
import com.miraclesoft.chatapplication.entity.User;
import com.miraclesoft.chatapplication.repository.ChatConversationRepository;
import com.miraclesoft.chatapplication.repository.ChatMessageRepository;
import com.miraclesoft.chatapplication.repository.UserRepository;

@Service
public class ChatHistoryService {

	private final UserRepository userRepository;
	private final ChatConversationRepository conversationRepository;
	private final ChatMessageRepository messageRepository;

	public ChatHistoryService(UserRepository userRepository, ChatConversationRepository conversationRepository,
			ChatMessageRepository messageRepository) {
		this.userRepository = userRepository;
		this.conversationRepository = conversationRepository;
		this.messageRepository = messageRepository;
	}

	public List<ChatConversationResponse> getConversations(String authenticatedEmail) {
		User user = getUser(authenticatedEmail);

		return conversationRepository.findAllByUserOrderByUpdatedAtDesc(user).stream()
				.map(conversation -> new ChatConversationResponse(conversation.getId(), conversation.getTitle(),
						conversation.getCreatedAt(), conversation.getUpdatedAt()))
				.toList();
	}

	public List<ChatMessageResponse> getMessages(Long conversationId, String authenticatedEmail) {
		User user = getUser(authenticatedEmail);

		ChatConversation conversation = conversationRepository.findByIdAndUser(conversationId, user)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));

		return messageRepository.findAllByConversationOrderByCreatedAtAsc(conversation).stream()
				.map(message -> new ChatMessageResponse(message.getId(), message.getQuestion(), message.getAnswer(),
						message.getTaskType(), message.getModelPreference(), message.getModelUsed(),
						message.getCreatedAt()))
				.toList();
	}

	private User getUser(String email) {
		return userRepository.findByEmail(email).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
	}
}