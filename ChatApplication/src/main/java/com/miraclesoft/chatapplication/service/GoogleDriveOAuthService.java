package com.miraclesoft.chatapplication.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import com.miraclesoft.chatapplication.entity.GoogleDriveConnection;
import com.miraclesoft.chatapplication.entity.GoogleOAuthState;
import com.miraclesoft.chatapplication.entity.User;
import com.miraclesoft.chatapplication.repository.GoogleDriveConnectionRepository;
import com.miraclesoft.chatapplication.repository.GoogleOAuthStateRepository;
import com.miraclesoft.chatapplication.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GoogleDriveOAuthService {

	private final RestClient.Builder restClientBuilder;

	private final UserRepository userRepository;
	private final GoogleDriveConnectionRepository connectionRepository;
	private final GoogleOAuthStateRepository stateRepository;
	private final TokenEncryptionService encryptionService;

	@Value("${google.oauth.client-id}")
	private String clientId;

	@Value("${google.oauth.client-secret}")
	private String clientSecret;

	@Value("${google.oauth.redirect-uri}")
	private String redirectUri;

	private static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";

	private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";

	private static final String USER_INFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";

	private static final String REVOCATION_URL = "https://oauth2.googleapis.com/revoke";

	private static final String DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file";

	private static final String SCOPES = "openid email profile " + DRIVE_SCOPE;

	private static final long STATE_VALIDITY_MINUTES = 10;

	private RestClient restClient() {
		return restClientBuilder.build();
	}

	@Transactional
	public String createAuthorizationUrl(String userEmail) {

		User user = userRepository.findByEmail(userEmail)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

		byte[] randomBytes = new byte[32];
		new SecureRandom().nextBytes(randomBytes);
		String state = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
		GoogleOAuthState oauthState = new GoogleOAuthState();
		oauthState.setStateHash(hashState(state));
		oauthState.setUserId(user.getId());
		oauthState.setExpiresAt(Instant.now().plusSeconds(STATE_VALIDITY_MINUTES * 60));
		stateRepository.save(oauthState);
		return UriComponentsBuilder.fromUriString(AUTH_URL).queryParam("client_id", clientId)
				.queryParam("redirect_uri", redirectUri).queryParam("response_type", "code").queryParam("scope", SCOPES)
				.queryParam("access_type", "offline").queryParam("include_granted_scopes", "true")
				.queryParam("prompt", "consent").queryParam("state", state).build().encode().toUriString();
	}

	@Transactional
	public void completeAuthorization(String code, String state) {

		if (code == null || code.isBlank() || state == null || state.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Google OAuth callback");
		}
		GoogleOAuthState oauthState = stateRepository.findByStateHash(hashState(state)).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired OAuth state"));
		// Consume the state so it cannot be reused.
		stateRepository.delete(oauthState);
		if (oauthState.getExpiresAt().isBefore(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OAuth state expired");
		}
		User user = userRepository.findById(oauthState.getUserId()).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Initiating user no longer exists"));
		Map<String, Object> tokenResponse = exchangeCode(code);
		String accessToken = stringValue(tokenResponse.get("access_token"));
		String refreshToken = stringValue(tokenResponse.get("refresh_token"));
		if (accessToken == null) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google did not return an access token");
		}
		GoogleDriveConnection connection = connectionRepository.findByUserId(user.getId())
				.orElseGet(GoogleDriveConnection::new);
		// Google may omit refresh_token when the user has already
		// authorized this application. Preserve the existing token.
		if (refreshToken != null) {
			connection.setEncryptedRefreshToken(encryptionService.encrypt(refreshToken));
		} else if (connection.getEncryptedRefreshToken() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Google did not provide a refresh token. "
					+ "Please revoke the previous app permission " + "and connect again.");
		}
		Map<String, Object> userInfo = getUserInfo(accessToken);
		String googleEmail = stringValue(userInfo.get("email"));
		if (googleEmail == null) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
					"Unable to identify the connected Google account");
		}
		connection.setUserId(user.getId());
		connection.setGoogleEmail(googleEmail);
		connection.setGrantedScopes(stringValue(tokenResponse.get("scope")));
		connectionRepository.save(connection);
	}

	private Map<String, Object> exchangeCode(String code) {
		LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("code", code);
		form.add("client_id", clientId);
		form.add("client_secret", clientSecret);
		form.add("redirect_uri", redirectUri);
		form.add("grant_type", "authorization_code");
		return postForm(TOKEN_URL, form);
	}

	private Map<String, Object> getUserInfo(String accessToken) {
		return restClient().get().uri(USER_INFO_URL).headers(headers -> headers.setBearerAuth(accessToken)).retrieve()
				.body(Map.class);
	}

	public String getAccessTokenForUser(String userEmail) {
		User user = userRepository.findByEmail(userEmail)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
		GoogleDriveConnection connection = connectionRepository.findByUserId(user.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Google Drive is not connected"));
		String refreshToken = encryptionService.decrypt(connection.getEncryptedRefreshToken());
		LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("client_id", clientId);
		form.add("client_secret", clientSecret);
		form.add("refresh_token", refreshToken);
		form.add("grant_type", "refresh_token");
		Map<String, Object> response;
		try {
			response = postForm(TOKEN_URL, form);
		} catch (Exception ex) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"Google authorization expired or was revoked. " + "Please reconnect Google Drive.");
		}
		String accessToken = stringValue(response.get("access_token"));
		if (accessToken == null) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to refresh Google access token");
		}
		return accessToken;
	}

	@Transactional
	public void disconnect(String userEmail) {
		User user = userRepository.findByEmail(userEmail)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
		connectionRepository.findByUserId(user.getId()).ifPresent(connection -> {
			String refreshToken = encryptionService.decrypt(connection.getEncryptedRefreshToken());
			try {
				LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
				form.add("token", refreshToken);
				postForm(REVOCATION_URL, form);
			} catch (Exception ignored) {
				// Delete local credentials even if Google
				// revocation cannot be reached.
			}
			connectionRepository.delete(connection);
		});
	}

	public GoogleDriveConnection getConnection(String userEmail) {

		User user = userRepository.findByEmail(userEmail)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
		return connectionRepository.findByUserId(user.getId()).orElse(null);
	}

	private Map<String, Object> postForm(String url, LinkedMultiValueMap<String, String> form) {

		return restClient().post().uri(url).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve()
				.body(Map.class);
	}

	private String hashState(String state) {

		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(state.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(hash);
		} catch (Exception ex) {
			throw new IllegalStateException("Unable to hash OAuth state", ex);
		}
	}

	private String stringValue(Object value) {

		if (value == null) {
			return null;
		}
		String result = value.toString();
		return result.isBlank() ? null : result;
	}

}
