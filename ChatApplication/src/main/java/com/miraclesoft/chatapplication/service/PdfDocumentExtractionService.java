package com.miraclesoft.chatapplication.service;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PdfDocumentExtractionService {

	private static final int MAX_PAGES = 100;
	private static final int MAX_EXTRACTED_CHARACTERS = 80_000;

	public String extractText(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload a PDF file.");
		}

		String filename = file.getOriginalFilename();
		if (filename == null || !filename.toLowerCase().endsWith(".pdf")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF files are supported.");
		}

		try {
			byte[] bytes = file.getBytes();
			if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F'
					|| bytes[4] != '-') {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid PDF.");
			}

			try (PDDocument document = Loader.loadPDF(bytes)) {
				if (document.getNumberOfPages() == 0) {
					throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF contains no pages.");
				}
				if (document.getNumberOfPages() > MAX_PAGES) {
					throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
							"PDFs cannot contain more than " + MAX_PAGES + " pages.");
				}

				String text = new PDFTextStripper().getText(document).strip();
				if (text.isBlank()) {
					throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
							"No selectable text was found. Scanned PDFs require OCR, which is not enabled yet.");
				}
				if (text.length() > MAX_EXTRACTED_CHARACTERS) {
					throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
							"The extracted document is too large for this version. Please use a shorter PDF.");
				}
				return text;
			}
		} catch (ResponseStatusException exception) {
			throw exception;
		} catch (IOException | RuntimeException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Unable to read this PDF. It may be damaged, encrypted, or unsupported.", exception);
		}
	}
}