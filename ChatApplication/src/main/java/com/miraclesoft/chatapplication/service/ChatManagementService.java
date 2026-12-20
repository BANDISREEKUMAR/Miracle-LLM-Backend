package com.miraclesoft.chatapplication.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miraclesoft.chatapplication.dto.ChatMessageResponse;
import com.miraclesoft.chatapplication.dto.CreateShareRequest;
import com.miraclesoft.chatapplication.dto.ShareLinkResponse;
import com.miraclesoft.chatapplication.dto.SharedConversationResponse;
import com.miraclesoft.chatapplication.entity.ChatConversation;
import com.miraclesoft.chatapplication.entity.SharedChat;
import com.miraclesoft.chatapplication.entity.User;
import com.miraclesoft.chatapplication.repository.ChatConversationRepository;
import com.miraclesoft.chatapplication.repository.ChatMessageRepository;
import com.miraclesoft.chatapplication.repository.SharedChatRepository;
import com.miraclesoft.chatapplication.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatManagementService {

	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private static final Set<Integer> ALLOWED_EXPIRATION_DAYS = Set.of(1, 7, 30);

	private final UserRepository userRepository;
	private final ChatConversationRepository conversationRepository;
	private final ChatMessageRepository messageRepository;
	private final SharedChatRepository sharedChatRepository;

	@Value("${app.sharing.base-url:http://localhost:5173}")
	private String frontendBaseUrl;

	// DELETE CONVERSATION

	@Transactional
	public void deleteConversation(Long conversationId, String authenticatedEmail) {

		User user = getUser(authenticatedEmail);
		ChatConversation conversation = getOwnedConversation(conversationId, user);
		// Delete sharing records first.
		sharedChatRepository.deleteAllByConversationId(conversation.getId());
		// Delete associated messages.
		messageRepository.deleteAllByConversation(conversation);
		// Finally delete the conversation.
		conversationRepository.delete(conversation);
	}

	// CREATE SHARE LINK

	@Transactional
	public ShareLinkResponse createShareLink(Long conversationId, String authenticatedEmail,
			CreateShareRequest request) {

		User user = getUser(authenticatedEmail);
		ChatConversation conversation = getOwnedConversation(conversationId, user);
		Integer expirationDays = request == null ? null : request.expirationDays();
		if (expirationDays != null && !ALLOWED_EXPIRATION_DAYS.contains(expirationDays)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Expiration must be 1, 7 or 30 days, or null for no expiration");
		}

		// Revoke the previous link, if one exists.
		sharedChatRepository.findFirstByConversationIdAndRevokedAtIsNullOrderByCreatedAtDesc(conversationId)
				.ifPresent(existing -> {
					existing.setRevokedAt(LocalDateTime.now());
					sharedChatRepository.save(existing);
				});

		// Generate a cryptographically secure token.
		String rawToken = generateToken();
		LocalDateTime expiresAt = expirationDays == null ? null : LocalDateTime.now().plusDays(expirationDays);
		SharedChat sharedChat = new SharedChat();
		sharedChat.setConversation(conversation);
		sharedChat.setCreatedBy(user);
		// Only the SHA-256 hash is persisted.
		sharedChat.setTokenHash(sha256(rawToken));
		sharedChat.setExpiresAt(expiresAt);
		sharedChat = sharedChatRepository.save(sharedChat);
		String baseUrl = frontendBaseUrl == null ? "http://localhost:5173" : frontendBaseUrl.strip();
		while (baseUrl.endsWith("/")) {
			baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
		}
		String shareUrl = baseUrl + "/shared/" + rawToken;
		return new ShareLinkResponse(shareUrl, sharedChat.getCreatedAt(), sharedChat.getExpiresAt());
	}

	// GET PUBLIC SHARED CONVERSATION

	@Transactional(readOnly = true)
	public SharedConversationResponse getSharedConversation(String rawToken) {

		if (rawToken == null || rawToken.isBlank() || rawToken.length() > 200) {

			throw sharedLinkNotFound();
		}

		String tokenHash = sha256(rawToken);

		SharedChat sharedChat = sharedChatRepository.findByTokenHash(tokenHash).orElseThrow(this::sharedLinkNotFound);

		LocalDateTime now = LocalDateTime.now();

		// Reject revoked links.
		if (sharedChat.getRevokedAt() != null) {
			throw sharedLinkNotFound();
		}

		// Reject expired links.
		if (sharedChat.getExpiresAt() != null && !sharedChat.getExpiresAt().isAfter(now)) {

			throw sharedLinkNotFound();
		}

		ChatConversation conversation = sharedChat.getConversation();

		var messages = messageRepository.findAllByConversationOrderByCreatedAtAsc(conversation).stream()
				.map(message -> new ChatMessageResponse(message.getId(), message.getQuestion(), message.getAnswer(),
						message.getTaskType(), message.getModelPreference(), message.getModelUsed(),
						message.getCreatedAt()))
				.toList();

		return new SharedConversationResponse(conversation.getTitle(), conversation.getCreatedAt(),
				conversation.getUpdatedAt(), messages);
	}

	// REVOKE SHARE LINK

	@Transactional
	public void revokeShareLink(Long conversationId, String authenticatedEmail) {

		User user = getUser(authenticatedEmail);

		// Verify conversation ownership.
		getOwnedConversation(conversationId, user);

		SharedChat sharedChat = sharedChatRepository
				.findFirstByConversationIdAndRevokedAtIsNullOrderByCreatedAtDesc(conversationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
						"No active sharing link exists for this conversation"));

		sharedChat.setRevokedAt(LocalDateTime.now());

		sharedChatRepository.save(sharedChat);
	}

	// USER LOOKUP

	private User getUser(String email) {

		return userRepository.findByEmail(email).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
	}

	// CONVERSATION OWNERSHIP VALIDATION

	private ChatConversation getOwnedConversation(Long conversationId, User user) {

		return conversationRepository.findByIdAndUser(conversationId, user)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));
	}

	// SECURE TOKEN GENERATION

	private String generateToken() {

		byte[] bytes = new byte[32];

		SECURE_RANDOM.nextBytes(bytes);

		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	// SHA-256 TOKEN HASHING

	private String sha256(String value) {

		try {

			byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));

			return java.util.HexFormat.of().formatHex(digest);

		} catch (NoSuchAlgorithmException exception) {

			throw new IllegalStateException("SHA-256 is not available", exception);
		}
	}

	// SAME RESPONSE FOR UNKNOWN, EXPIRED AND REVOKED LINKS

	private ResponseStatusException sharedLinkNotFound() {

		return new ResponseStatusException(HttpStatus.NOT_FOUND, "This sharing link is invalid or unavailable");
	}
}
