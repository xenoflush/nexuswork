package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubWebhookDeliveryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: Webhook 전달 ID 멱등성 검사를 담당하는 JPA 리포지토리.
 */
public interface GithubWebhookDeliveryRepository extends JpaRepository<GithubWebhookDeliveryEntity, String> {
}
