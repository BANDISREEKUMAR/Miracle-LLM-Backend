package com.miraclesoft.chatapplication.dto;

import java.util.List;

public record DriveDocumentAnalysisRequest(List<String> fileIds, ChatRequest chatRequest) {
}
