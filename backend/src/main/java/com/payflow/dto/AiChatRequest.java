package com.payflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiChatRequest(
        @NotBlank @Size(max = 2000) String question,
        @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "Month must use the YYYY-MM format")
                String month) {}
