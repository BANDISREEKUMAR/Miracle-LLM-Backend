package com.miraclesoft.chatapplication.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.miraclesoft.chatapplication.dto.ExtractedDocument;

@Service
public class DocumentExtractionService {

	private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
	private static final int MAX_FILES = 10;
	private static final int MAX_EXTRACTED_CHARACTERS = 80_000;
	private static final int MAX_TOTAL_CHARACTERS = 200_000;

	private final PdfDocumentExtractionService pdfExtractionService;
	private final ObjectMapper objectMapper = new ObjectMapper();

	public DocumentExtractionService(PdfDocumentExtractionService pdfExtractionService) {
		this.pdfExtractionService = pdfExtractionService;
	}

	public List<ExtractedDocument> extractDocuments(List<MultipartFile> files) {

		if (files == null || files.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload at least one document.");
		}
		if (files.size() > MAX_FILES) {
			throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
					"You can upload a maximum of 10 documents at once.");
		}
		List<ExtractedDocument> documents = new ArrayList<>();
		int totalCharacters = 0;
		for (MultipartFile file : files) {
			ExtractedDocument document = extractDocument(file);
			totalCharacters += document.content().length();
			if (totalCharacters > MAX_TOTAL_CHARACTERS) {
				throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
						"Combined document content exceeds the 200,000-character limit.");
			}
			documents.add(document);
		}
		return documents;
	}

	private ExtractedDocument extractDocument(MultipartFile file) {

		validateFile(file);

		String filename = file.getOriginalFilename();
		String extension = getExtension(filename);
		try {
			String content = switch (extension) {
			case "pdf" -> pdfExtractionService.extractText(file);
			case "docx" -> extractDocx(file);
			case "xlsx" -> extractXlsx(file);
			case "json" -> extractJson(file);
			default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported file type: " + extension);
			};
			content = content.strip();
			if (content.isBlank()) {
				throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
						"No readable content found in " + filename);
			}
			if (content.length() > MAX_EXTRACTED_CHARACTERS) {
				throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
						"Extracted content exceeds the 80,000-character limit for " + filename);
			}
			return new ExtractedDocument(filename, extension.toUpperCase(Locale.ROOT), content);
		} catch (ResponseStatusException exception) {
			throw exception;
		} catch (IOException | RuntimeException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Unable to extract content from " + filename + ". The file may be damaged or unsupported.",
					exception);
		}
	}

	private String extractDocx(MultipartFile file) throws IOException {

		StringBuilder content = new StringBuilder();
		try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(file.getBytes()))) {
			// Preserve the order of paragraphs and tables.
			for (IBodyElement element : document.getBodyElements()) {
				if (element instanceof XWPFParagraph paragraph) {
					String text = paragraph.getText();
					if (text != null && !text.isBlank()) {
						content.append(text).append('\n');
					}
				} else if (element instanceof XWPFTable table) {
					content.append("\n[Table]\n");
					for (XWPFTableRow row : table.getRows()) {
						List<String> cells = new ArrayList<>();
						for (XWPFTableCell cell : row.getTableCells()) {
							cells.add(cell.getText().strip());
						}
						content.append(String.join(" | ", cells)).append('\n');
					}
					content.append("[End Table]\n");
				}
				checkCharacterLimit(content);
			}
		}
		return content.toString();
	}

	private String extractXlsx(MultipartFile file) throws IOException {
		StringBuilder content = new StringBuilder();
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(file.getBytes()))) {
			if (workbook.getNumberOfSheets() == 0) {
				throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
						"The Excel workbook contains no worksheets.");
			}
			DataFormatter formatter = new DataFormatter();
			FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
			for (Sheet sheet : workbook) {
				content.append("\n[Worksheet: ").append(sheet.getSheetName()).append("]\n");
				for (Row row : sheet) {
					List<String> values = new ArrayList<>();
					for (int i = 0; i < row.getLastCellNum(); i++) {
						Cell cell = row.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
						String value = cell == null ? "" : formatter.formatCellValue(cell, evaluator);
						values.add(value);
					}
					if (!values.isEmpty()) {
						content.append(String.join(" | ", values)).append('\n');
					}
					checkCharacterLimit(content);
				}
				content.append("[End Worksheet]\n");
			}
		}

		return content.toString();
	}

	private String extractJson(MultipartFile file) throws IOException {
		JsonNode json = objectMapper.readTree(file.getBytes());
		if (json == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The JSON file is empty or invalid.");
		}
		return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(json);
	}

	private void validateFile(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload a valid document.");
		}
		if (file.getSize() > MAX_FILE_SIZE) {
			throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
					"Each document must be smaller than 10 MB.");
		}
		String filename = file.getOriginalFilename();
		if (filename == null || filename.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid filename.");
		}
		String extension = getExtension(filename);
		if (!List.of("pdf", "docx", "xlsx", "json").contains(extension)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Only PDF, DOCX, XLSX and JSON files are supported.");
		}
	}

	private String getExtension(String filename) {
		int index = filename.lastIndexOf('.');
		if (index <= 0 || index == filename.length() - 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file extension.");
		}
		return filename.substring(index + 1).toLowerCase(Locale.ROOT);
	}

	private void checkCharacterLimit(StringBuilder content) {
		if (content.length() > MAX_EXTRACTED_CHARACTERS) {
			throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
					"Extracted document exceeds the 80,000-character limit.");
		}
	}
}
