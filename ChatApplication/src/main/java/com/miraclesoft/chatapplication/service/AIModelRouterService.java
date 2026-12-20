
package com.miraclesoft.chatapplication.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.miraclesoft.chatapplication.ai.AITaskType;
import com.miraclesoft.chatapplication.ai.AIModelRoute;
import com.miraclesoft.chatapplication.ai.GeminiModelType;

@Service
public class AIModelRouterService {

	private static final List<String> REASONING_KEYWORDS = List.of("analyze", "analyse", "architecture", "root cause",
			"trade-off", "evaluate", "compare", "optimization", "optimize", "scalability", "security issues",
			"complex problem", "design a system", "step by step");

	private static final List<String> CODING_KEYWORDS = List.of("code", "program", "java", "python", "spring boot",
			"spring security", "react", "javascript", "typescript", "sql", "database", "api", "debug", "exception",
			"stack trace", "implementation", "algorithm", "compile error", "error", "function", "class", "method");

	public AIModelRoute route(String message) {

		String input = message.toLowerCase();
		AITaskType taskType;
		if (containsKeyword(input, REASONING_KEYWORDS)) {
			taskType = AITaskType.REASONING;
		} else if (containsKeyword(input, CODING_KEYWORDS)) {
			taskType = AITaskType.CODING;
		} else {
			taskType = AITaskType.SIMPLE;
		}

		GeminiModelType modelType = switch (taskType) {
		case SIMPLE -> GeminiModelType.FAST;
		case CODING -> GeminiModelType.GENERAL;
		case REASONING -> GeminiModelType.REASONING;
		case MANUAL -> throw new IllegalStateException("MANUAL is not an automatic routing category");
		};
		return new AIModelRoute(taskType, modelType);
	}

	private boolean containsKeyword(String message, List<String> keywords) {
		return keywords.stream().anyMatch(message::contains);
	}
}
