package com.payflow.controller;

import java.util.List;

import com.payflow.dto.AiChatRequest;
import com.payflow.dto.AiChatResponse;
import com.payflow.dto.AiInsightResponse;
import com.payflow.security.PayflowUserDetails;
import com.payflow.service.AiService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/chat")
    public AiChatResponse chat(
            @AuthenticationPrincipal PayflowUserDetails user, @Valid @RequestBody AiChatRequest request) {
        return aiService.chat(user.getUserId(), request);
    }

    @PostMapping("/insights/monthly")
    public AiInsightResponse generateMonthlyInsight(
            @AuthenticationPrincipal PayflowUserDetails user,
            @RequestParam(required = false) String month) {
        return aiService.generateMonthlyInsight(user.getUserId(), month);
    }

    @GetMapping("/insights")
    public List<AiInsightResponse> getMonthlyInsights(
            @AuthenticationPrincipal PayflowUserDetails user,
            @RequestParam(required = false) String month) {
        return aiService.getMonthlyInsights(user.getUserId(), month);
    }
}
