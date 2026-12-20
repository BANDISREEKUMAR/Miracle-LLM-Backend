package com.miraclesoft.chatapplication.controller;

import java.net.URI;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.miraclesoft.chatapplication.entity.GoogleDriveConnection;
import com.miraclesoft.chatapplication.service.GoogleDriveOAuthService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/google-drive")
@RequiredArgsConstructor
public class GoogleDriveOAuthController {

	private final GoogleDriveOAuthService oauthService;

	@Value("${app.frontend-url}")
	private String frontendUrl;

	@PostMapping("/connect")
	public ResponseEntity<?> connect(Authentication authentication) {

		String authorizationUrl = oauthService.createAuthorizationUrl(authentication.getName());

		return ResponseEntity.ok(Map.of("authorizationUrl", authorizationUrl));
	}

	@GetMapping("/callback")
	public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
			@RequestParam(required = false) String state, @RequestParam(required = false) String error) {

		String redirectUrl;

		try {
			if (error != null) {
				redirectUrl = frontendUrl + "?googleDrive=error";
			} else {
				oauthService.completeAuthorization(code, state);

				redirectUrl = frontendUrl + "?googleDrive=connected";
			}

		} catch (Exception ex) {
			redirectUrl = frontendUrl + "?googleDrive=error";
		}

		HttpHeaders headers = new HttpHeaders();
		headers.setLocation(URI.create(redirectUrl));

		return new ResponseEntity<>(headers, HttpStatus.FOUND);
	}

	@GetMapping("/status")
	public ResponseEntity<?> status(Authentication authentication) {

		GoogleDriveConnection connection = oauthService.getConnection(authentication.getName());

		if (connection == null) {
			return ResponseEntity.ok(Map.of("connected", false));
		}

		return ResponseEntity.ok(Map.of("connected", true, "googleEmail", connection.getGoogleEmail(), "connectedAt",
				connection.getConnectedAt()));
	}

	@DeleteMapping("/disconnect")
	public ResponseEntity<?> disconnect(Authentication authentication) {

		oauthService.disconnect(authentication.getName());

		return ResponseEntity.ok(Map.of("message", "Google Drive disconnected successfully"));
	}
}
