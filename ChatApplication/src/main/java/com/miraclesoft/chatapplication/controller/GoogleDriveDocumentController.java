package com.miraclesoft.chatapplication.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.miraclesoft.chatapplication.dto.DriveDocumentAnalysisRequest;
import com.miraclesoft.chatapplication.service.ChatService;
import com.miraclesoft.chatapplication.service.DocumentExtractionService;
import com.miraclesoft.chatapplication.service.GoogleDriveService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class GoogleDriveDocumentController {

	private final GoogleDriveService googleDriveService;
	private final DocumentExtractionService extractionService;
	private final ChatService chatService;

	@PostMapping("/analyze-drive")
	public ResponseEntity<?> analyzeDriveDocuments(@RequestBody DriveDocumentAnalysisRequest request,
			Authentication authentication) {
		if (request.fileIds() == null || request.fileIds().isEmpty()) {
			throw new IllegalArgumentException("Please select at least one Google Drive file");
		}
		// Download selected files using the authenticated user's account.
		List<MultipartFile> driveFiles = googleDriveService.downloadSelectedFiles(authentication.getName(),
				request.fileIds());
		// Reuse existing document extraction.
		var extractedDocuments = extractionService.extractDocuments(driveFiles);
		StringBuilder combinedText = new StringBuilder();
		for (var document : extractedDocuments) {
			combinedText.append("\n\n===== DOCUMENT: ").append(document.fileName()).append(" (")
					.append(document.fileType()).append(") =====\n").append(document.content());
		}
		// Reuse existing ChatService.
		var response = chatService.generateDocumentResponse(request.chatRequest(), authentication.getName(),
				combinedText.toString());
		return ResponseEntity.ok(response);
	}
}
