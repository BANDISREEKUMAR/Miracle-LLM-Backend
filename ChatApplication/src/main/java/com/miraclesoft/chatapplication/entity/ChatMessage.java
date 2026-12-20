package com.miraclesoft.chatapplication.entity;

import java.time.LocalDateTime;

import com.miraclesoft.chatapplication.ai.AIModelPreference;

import jakarta.persistence.*;

@Entity
@Table(name = "chat_messages", indexes = {
		@Index(name = "idx_chat_message_conversation_created", columnList = "conversation_id, created_at") })
public class ChatMessage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conversation_id", nullable = false)
	private ChatConversation conversation;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String question;

//	@Column(nullable = false, columnDefinition = "LONGTEXT")
//	private String answer;
	@Column(nullable = false, columnDefinition = "TEXT")
	private String answer;

	@Column(nullable = false, length = 20)
	private String taskType;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 40)
	private AIModelPreference modelPreference;

	@Column(nullable = false, length = 100)
	private String modelUsed;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now();
	}

	public Long getId() {
		return id;
	}

	public ChatConversation getConversation() {
		return conversation;
	}

	public String getQuestion() {
		return question;
	}

	public String getAnswer() {
		return answer;
	}

	public String getTaskType() {
		return taskType;
	}

	public AIModelPreference getModelPreference() {
		return modelPreference;
	}

	public String getModelUsed() {
		return modelUsed;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setConversation(ChatConversation conversation) {
		this.conversation = conversation;
	}

	public void setQuestion(String question) {
		this.question = question;
	}

	public void setAnswer(String answer) {
		this.answer = answer;
	}

	public void setTaskType(String taskType) {
		this.taskType = taskType;
	}

	public void setModelPreference(AIModelPreference modelPreference) {
		this.modelPreference = modelPreference;
	}

	public void setModelUsed(String modelUsed) {
		this.modelUsed = modelUsed;
	}
}
