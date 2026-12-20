package com.miraclesoft.chatapplication.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.miraclesoft.chatapplication.ai.AIModelPreference;
import com.miraclesoft.chatapplication.dto.ChatRequest;
import com.miraclesoft.chatapplication.dto.ChatResponse;
import com.miraclesoft.chatapplication.dto.ExtractedDocument;
import com.miraclesoft.chatapplication.service.ChatService;
import com.miraclesoft.chatapplication.service.DocumentExtractionService;

@RestController
@RequestMapping("/api/documents")
public class DocumentAnalysisController {

	private final DocumentExtractionService extractionService;
	private final ChatService chatService;

	public DocumentAnalysisController(DocumentExtractionService extractionService, ChatService chatService) {

		this.extractionService = extractionService;
		this.chatService = chatService;
	}

	@PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ChatResponse> analyzeDocument(

			@RequestParam(value = "file", required = false) MultipartFile file,

			@RequestParam(value = "files", required = false) List<MultipartFile> files,

			@RequestParam("question") String question,

			@RequestParam(value = "modelPreference", required = false) AIModelPreference modelPreference,

			@RequestParam(value = "conversationId", required = false) Long conversationId,

			Authentication authentication) {

		if (question == null || question.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question cannot be empty.");
		}

		if (question.length() > 2_000) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question cannot exceed 2000 characters.");
		}

		// Supports both the old single-file request and new multi-file request.
		List<MultipartFile> uploadedFiles = new ArrayList<>();

		if (file != null && !file.isEmpty()) {
			uploadedFiles.add(file);
		}

		if (files != null) {
			uploadedFiles.addAll(files);
		}

		// Extract all selected documents.
		List<ExtractedDocument> documents = extractionService.extractDocuments(uploadedFiles);

		// Preserve document names and separate each document's content.
		StringBuilder extractedText = new StringBuilder();

		for (ExtractedDocument document : documents) {

			extractedText.append("\n\n========== DOCUMENT ==========\n");

			extractedText.append("Filename: ").append(document.fileName()).append("\n");

			extractedText.append("File type: ").append(document.fileType()).append("\n\n");

			extractedText.append(document.content());

			extractedText.append("\n========== END DOCUMENT ==========\n");
		}

		ChatRequest chatRequest = new ChatRequest(question.strip(), modelPreference, conversationId);

		// Reuse your existing AI document-analysis implementation.
		ChatResponse response = chatService.generateDocumentResponse(chatRequest, authentication.getName(),
				extractedText.toString());

		return ResponseEntity.ok(response);
	}
}
