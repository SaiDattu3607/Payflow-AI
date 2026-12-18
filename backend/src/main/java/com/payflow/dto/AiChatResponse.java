package com.payflow.dto;

import java.time.Instant;

public record AiChatResponse(String answer, Instant generatedAt) {}
