
package com.miraclesoft.chatapplication.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.miraclesoft.chatapplication.dto.SharedConversationResponse;
import com.miraclesoft.chatapplication.service.ChatManagementService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/public/shared-chats")
@RequiredArgsConstructor
public class PublicSharedChatController {

	private final ChatManagementService chatManagementService;

	@GetMapping("/{token}")
	public ResponseEntity<SharedConversationResponse> getSharedConversation(@PathVariable String token) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(chatManagementService.getSharedConversation(token));
	}
}
