package com.nexuswork.workspace.repository;

import com.nexuswork.workspace.domain.UserEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 사용자 계정 조회 및 저장을 담당하는 JPA 리포지토리.
 */
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    List<UserEntity> findByIdIn(Collection<Long> ids);
}
