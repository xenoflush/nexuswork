package com.nexuswork.github.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.github.dto.GithubDtos.WebhookProcessResult;
import com.nexuswork.github.service.GithubWebhookService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub.com으로부터 전달되는 Webhook 요청을 원시 바이트와 함께 수신해 HMAC 서명 검증을 위임한다.
 */
@RestController
@RequestMapping("/api/v1/webhooks/github")
@RequiredArgsConstructor
public class GithubWebhookController {

    private final GithubWebhookService webhookService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: X-Hub-Signature-256 및 X-GitHub-Delivery 헤더와 원문 바이트로 GitHub 이벤트를 처리한다.
     */
    @PostMapping("/{bindingId}")
    public ApiResponse<WebhookProcessResult> receiveWebhook(
            @PathVariable Long bindingId,
            @RequestHeader(value = "X-GitHub-Delivery", required = false) String deliveryId,
            @RequestHeader(value = "X-GitHub-Event", defaultValue = "ping") String eventType,
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signatureHeader,
            @RequestBody byte[] rawPayload
    ) {
        return ApiResponse.ok(webhookService.verifyAndProcess(
                bindingId, deliveryId, eventType, signatureHeader, rawPayload
        ));
    }
}
