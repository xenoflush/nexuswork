package com.nexuswork.config;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: JPA 리포지토리와 충돌 없이 @Mapper 어노테이션이 부여된 MyBatis 조회 매퍼만 선택적으로 스캔한다.
 */
@Configuration
@MapperScan(basePackages = "com.nexuswork", annotationClass = Mapper.class)
public class MyBatisConfig {
}
