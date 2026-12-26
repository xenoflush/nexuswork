package com.nexuswork;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: IntelliJ IDEA에서 단일 프로세스로 작업 트래커 · 지식 베이스 통합 모듈러 모놀리스를 구동하는 메인 부트스트랩 클래스.
 */
@SpringBootApplication(scanBasePackages = "com.nexuswork")
@ConfigurationPropertiesScan(basePackages = "com.nexuswork")
@EnableScheduling
public class NexusWorkApplication {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: Spring Boot 애플리케이션을 시작한다.
     */
    public static void main(String[] args) {
        SpringApplication.run(NexusWorkApplication.class, args);
    }
}
