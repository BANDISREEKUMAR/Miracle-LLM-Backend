
package com.miraclesoft.chatapplication.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.miraclesoft.chatapplication.dto.ChatConversationResponse;
import com.miraclesoft.chatapplication.dto.ChatMessageResponse;
import com.miraclesoft.chatapplication.dto.ChatRequest;
import com.miraclesoft.chatapplication.dto.ChatResponse;
import com.miraclesoft.chatapplication.dto.CreateShareRequest;
import com.miraclesoft.chatapplication.dto.ShareLinkResponse;
import com.miraclesoft.chatapplication.service.ChatManagementService;
import com.miraclesoft.chatapplication.service.ChatHistoryService;
import com.miraclesoft.chatapplication.service.ChatService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

	private final ChatService chatService;
	private final ChatHistoryService chatHistoryService;
	private final ChatManagementService chatManagementService;

	public ChatController(ChatService chatService, ChatHistoryService chatHistoryService,
			ChatManagementService chatManagementService) {
		this.chatService = chatService;
		this.chatHistoryService = chatHistoryService;
		this.chatManagementService = chatManagementService;
	}

	@PostMapping("/ask")
	public ResponseEntity<ChatResponse> ask(@Valid @RequestBody ChatRequest request, Authentication authentication) {
		return ResponseEntity.ok(chatService.generateResponse(request, authentication.getName()));
	}

	@GetMapping("/conversations")
	public ResponseEntity<List<ChatConversationResponse>> getConversations(Authentication authentication) {
		return ResponseEntity.ok(chatHistoryService.getConversations(authentication.getName()));
	}

	@GetMapping("/conversations/{conversationId}/messages")
	public ResponseEntity<List<ChatMessageResponse>> getMessages(@PathVariable Long conversationId,
			Authentication authentication) {
		return ResponseEntity.ok(chatHistoryService.getMessages(conversationId, authentication.getName()));
	}

	// DELETE CONVERSATION

	@DeleteMapping("/conversations/{conversationId}")
	public ResponseEntity<Void> deleteConversation(@PathVariable Long conversationId, Authentication authentication) {
		chatManagementService.deleteConversation(conversationId, authentication.getName());
		return ResponseEntity.noContent().build();
	}

	// CREATE SHARE LINK

	@PostMapping("/conversations/{conversationId}/share")
	public ResponseEntity<ShareLinkResponse> createShareLink(@PathVariable Long conversationId,
			@Valid @RequestBody(required = false) CreateShareRequest request, Authentication authentication) {
		return ResponseEntity
				.ok(chatManagementService.createShareLink(conversationId, authentication.getName(), request));
	}

	// REVOKE SHARE LINK
	@DeleteMapping("/conversations/{conversationId}/share")
	public ResponseEntity<Void> revokeShareLink(@PathVariable Long conversationId, Authentication authentication) {
		chatManagementService.revokeShareLink(conversationId, authentication.getName());
		return ResponseEntity.noContent().build();
	}
}
