package com.nexuswork.common.storage;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 웹 루트 외부 디렉토리에 첨부파일을 저장하고 경로 탐색(Path Traversal) 공격을 차단하는 로컬 스토리지 구현체.
 */
@Slf4j
@Component
public class LocalStorageAdapter implements StoragePort {

    private final Path rootLocation;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 설정된 저장 경로를 정규화하고 디렉토리가 없으면 생성한다.
     */
    public LocalStorageAdapter(@Value("${nexuswork.storage.local-dir:./data/attachments}") String localDir) {
        this.rootLocation = Paths.get(localDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootLocation);
        } catch (IOException ex) {
            throw new IllegalStateException("첨부파일 저장 디렉토리를 초기화할 수 없습니다.", ex);
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 저장 키의 경로 이탈 여부를 검증한 뒤 파일을 저장한다.
     */
    @Override
    public void store(String storageKey, InputStream inputStream) {
        Path destination = resolveSafePath(storageKey);
        try {
            Files.createDirectories(destination.getParent());
            Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            log.error("Failed to store file: key={}", storageKey, ex);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "파일 저장에 실패했습니다.");
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 저장 키에 대응하는 파일을 읽어 Resource로 반환한다.
     */
    @Override
    public Resource loadAsResource(String storageKey) {
        Path file = resolveSafePath(storageKey);
        try {
            Resource resource = new UrlResource(file.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "첨부파일을 찾을 수 없습니다.");
        } catch (MalformedURLException ex) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "첨부파일 경로가 유효하지 않습니다.");
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 물리 파일을 안전하게 삭제한다.
     */
    @Override
    public void delete(String storageKey) {
        Path file = resolveSafePath(storageKey);
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            log.warn("Failed to delete physical attachment: key={}", storageKey, ex);
        }
    }

    private Path resolveSafePath(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_FILE, "잘못된 파일 저장 키입니다.");
        }
        Path resolved = rootLocation.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootLocation)) {
            log.warn("Blocked path traversal attempt: key={}", storageKey);
            throw new BusinessException(ErrorCode.INVALID_FILE, "허용되지 않은 파일 경로입니다.");
        }
        return resolved;
    }
}
