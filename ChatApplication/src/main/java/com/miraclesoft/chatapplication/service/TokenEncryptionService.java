package com.miraclesoft.chatapplication.service;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TokenEncryptionService {

	@Value("${google.oauth.encryption-key}")
	private String encodedKey;

	private static final int IV_LENGTH = 12;
	private static final int TAG_LENGTH = 128;

	private SecretKeySpec getSecretKey() {
		byte[] key = Base64.getDecoder().decode(encodedKey);
		if (key.length != 32) {
			throw new IllegalStateException("Google token encryption key must be 32 bytes");
		}
		return new SecretKeySpec(key, "AES");
	}

	public String encrypt(String plainText) {
		try {
			byte[] iv = new byte[IV_LENGTH];
			new SecureRandom().nextBytes(iv);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, getSecretKey(), new GCMParameterSpec(TAG_LENGTH, iv));
			byte[] encrypted = cipher.doFinal(plainText.getBytes(java.nio.charset.StandardCharsets.UTF_8));
			byte[] combined = new byte[iv.length + encrypted.length];
			System.arraycopy(iv, 0, combined, 0, iv.length);
			System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
			return Base64.getEncoder().encodeToString(combined);
		} catch (Exception ex) {
			throw new IllegalStateException("Unable to encrypt Google refresh token", ex);
		}
	}

	public String decrypt(String encryptedText) {
		try {
			byte[] combined = Base64.getDecoder().decode(encryptedText);
			if (combined.length <= IV_LENGTH) {
				throw new IllegalArgumentException("Invalid encrypted token");
			}
			byte[] iv = Arrays.copyOfRange(combined, 0, IV_LENGTH);
			byte[] encrypted = Arrays.copyOfRange(combined, IV_LENGTH, combined.length);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), new GCMParameterSpec(TAG_LENGTH, iv));
			byte[] decrypted = cipher.doFinal(encrypted);
			return new String(decrypted, java.nio.charset.StandardCharsets.UTF_8);
		} catch (Exception ex) {
			throw new IllegalStateException("Unable to decrypt Google refresh token", ex);
		}
	}
}
