package com.miraclesoft.chatapplication.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

	@Bean
	public ChatClient chatClient(ChatClient.Builder builder) {
		return builder.defaultSystem("""
				You are a helpful AI assistant.

				Answer questions clearly and accurately.
				Explain technical concepts with practical examples.
				Use simple language when explaining complex topics.
				Structure answers using headings and bullet points
				whenever they improve readability.
				""").build();
	}
}