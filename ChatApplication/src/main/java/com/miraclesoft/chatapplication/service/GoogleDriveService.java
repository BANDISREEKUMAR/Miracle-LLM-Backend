package com.miraclesoft.chatapplication.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.miraclesoft.chatapplication.util.DriveMultipartFile;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GoogleDriveService {

	private final GoogleDriveOAuthService oauthService;
	private final RestClient.Builder restClientBuilder;
	private static final String DRIVE_API = "https://www.googleapis.com/drive/v3/files";
	private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
	private static final int MAX_FILES = 10;
	private static final String GOOGLE_DOC = "application/vnd.google-apps.document";
	private static final String GOOGLE_SHEET = "application/vnd.google-apps.spreadsheet";
	private static final String GOOGLE_SLIDE = "application/vnd.google-apps.presentation";

	private RestClient restClient() {
		return restClientBuilder.build();
	}

	public List<MultipartFile> downloadSelectedFiles(String userEmail, List<String> fileIds) {

		if (fileIds == null || fileIds.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one Google Drive file");
		}

		if (fileIds.size() > MAX_FILES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maximum 10 files are allowed");
		}

		if (new HashSet<>(fileIds).size() != fileIds.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate Drive file IDs are not allowed");
		}

		String accessToken = oauthService.getAccessTokenForUser(userEmail);

		List<MultipartFile> result = new ArrayList<>();

		for (String fileId : fileIds) {

			if (fileId == null || fileId.isBlank() || fileId.length() > 256) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Google Drive file ID");
			}

			result.add(downloadOneFile(fileId, accessToken));
		}

		return result;
	}

	private MultipartFile downloadOneFile(String fileId, String accessToken) {

		Map<String, Object> metadata;

		try {
			metadata = restClient().get()
					.uri(DRIVE_API + "/{id}" + "?fields=id,name,mimeType,size,capabilities(canDownload)", fileId)
					.headers(h -> h.setBearerAuth(accessToken)).retrieve().body(Map.class);

		} catch (Exception ex) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Unable to access the selected Google Drive file");
		}

		if (metadata == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google Drive returned empty file metadata");
		}

		String name = String.valueOf(metadata.get("name"));
		String mimeType = String.valueOf(metadata.get("mimeType"));

		Map<?, ?> capabilities = (Map<?, ?>) metadata.get("capabilities");

		if (capabilities == null || !Boolean.TRUE.equals(capabilities.get("canDownload"))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This Google Drive file cannot be downloaded");
		}

		Object sizeValue = metadata.get("size");

		if (sizeValue != null) {
			long size = Long.parseLong(sizeValue.toString());

			if (size > MAX_FILE_SIZE) {
				throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
						"Google Drive file exceeds the 10 MB limit: " + name);
			}
		}

		String exportMimeType = null;
		String extension = null;
		String contentType = mimeType;

		switch (mimeType) {

		case GOOGLE_DOC:
			extension = ".docx";
			exportMimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
			contentType = exportMimeType;
			break;

		case GOOGLE_SHEET:
			extension = ".xlsx";
			exportMimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
			contentType = exportMimeType;
			break;

		case GOOGLE_SLIDE:
			extension = ".pdf";
			exportMimeType = "application/pdf";
			contentType = exportMimeType;
			break;

		default:
			extension = getSupportedExtension(name);

			if (extension == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Unsupported Google Drive file format: " + name);
			}
		}

		byte[] fileContent;

		try {
			if (exportMimeType != null) {

				fileContent = restClient().get().uri(DRIVE_API + "/{id}/export?mimeType={mime}", fileId, exportMimeType)
						.headers(h -> h.setBearerAuth(accessToken)).retrieve().body(byte[].class);

			} else {

				fileContent = restClient().get().uri(DRIVE_API + "/{id}?alt=media", fileId)
						.headers(h -> h.setBearerAuth(accessToken)).retrieve().body(byte[].class);
			}

		} catch (Exception ex) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to download Google Drive file: " + name);
		}

		if (fileContent == null || fileContent.length == 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected Google Drive file is empty");
		}

		if (fileContent.length > MAX_FILE_SIZE) {
			throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
					"Downloaded file exceeds the 10 MB limit: " + name);
		}

		if (exportMimeType != null) {
			name = removeExtension(name) + extension;
		}

		return new DriveMultipartFile(name, contentType, fileContent);
	}

	private String getSupportedExtension(String filename) {

		String lower = filename.toLowerCase();

		if (lower.endsWith(".pdf"))
			return ".pdf";
		if (lower.endsWith(".docx"))
			return ".docx";
		if (lower.endsWith(".xlsx"))
			return ".xlsx";
		if (lower.endsWith(".json"))
			return ".json";

		return null;
	}

	private String removeExtension(String filename) {

		int dot = filename.lastIndexOf('.');

		if (dot > 0) {
			return filename.substring(0, dot);
		}

		return filename;
	}
}
