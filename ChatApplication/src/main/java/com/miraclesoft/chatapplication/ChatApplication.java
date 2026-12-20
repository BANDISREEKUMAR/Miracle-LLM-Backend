package com.miraclesoft.chatapplication;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ChatApplication {

	public static void main(String[] args) {
		// Load environment variables from .env
		Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
		// Make variables available to Spring Boot
		dotenv.entries().forEach(entry -> System.setProperty(entry.getKey(), entry.getValue()));
		SpringApplication.run(ChatApplication.class, args);
	}
}
