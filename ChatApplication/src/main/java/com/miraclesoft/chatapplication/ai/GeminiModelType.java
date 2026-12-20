
package com.miraclesoft.chatapplication.ai;

public enum GeminiModelType {

	FAST("gemini-3.5-flash-lite"), GENERAL("gemini-3.8-flash"), REASONING("gemini-4-hydrogen");

	private final String modelId;

	GeminiModelType(String modelId) {
		this.modelId = modelId;
	}

	public String getModelId() {
		return modelId;
	}
}
