package com.nexuswork.github.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: X-GitHub-Delivery UUID를 선점 기록해 Webhook 재전송 시 중복 처리를 차단하는 멱등성 테이블 엔티티.
 */
@Getter
@Entity
@Table(name = "github_webhook_delivery")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubWebhookDeliveryEntity {

    @Id
    @Column(name = "delivery_id", length = 100)
    private String deliveryId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "repo_full_name", length = 200)
    private String repoFullName;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 수신된 Webhook 배송 식별자 이력을 생성한다.
     */
    public GithubWebhookDeliveryEntity(String deliveryId, String eventType, String repoFullName) {
        this.deliveryId = deliveryId;
        this.eventType = eventType;
        this.repoFullName = repoFullName;
        this.processedAt = Instant.now();
    }
}
