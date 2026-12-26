package com.nexuswork.common.storage;

import java.io.InputStream;
import org.springframework.core.io.Resource;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 로컬 디스크와 외부 오브젝트 스토리지(S3/MinIO) 간 교체가 가능한 파일 저장소 추상화 포트.
 */
public interface StoragePort {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 난수화된 저장 키로 파일 스트림을 안전하게 저장한다.
     */
    void store(String storageKey, InputStream inputStream);

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 저장 키에 해당하는 파일을 읽기 전용 Resource로 로드한다.
     */
    Resource loadAsResource(String storageKey);

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 저장소에서 해당 키의 물리 파일을 삭제한다.
     */
    void delete(String storageKey);
}
