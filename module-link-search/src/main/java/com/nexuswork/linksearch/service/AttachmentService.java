package com.nexuswork.linksearch.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.common.storage.StoragePort;
import com.nexuswork.linksearch.domain.AttachmentEntity;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.AttachmentResponse;
import com.nexuswork.linksearch.mapper.LinkSearchQueryMapper;
import com.nexuswork.linksearch.repository.AttachmentRepository;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.repository.PageRepository;
import com.nexuswork.wiki.service.PageService;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 허용 확장자·크기·대상 권한을 검증하여 이슈·위키 첨부파일을 안전하게 업로드 및 다운로드한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttachmentService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;
    private static final long MAX_WORKSPACE_STORAGE_BYTES = 500L * 1024L * 1024L;
    private static final long MAX_ISSUE_ATTACHMENTS = 5L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp", "pdf", "txt", "md", "csv", "json", "zip", "docx", "xlsx", "pptx"
    );

    private final AttachmentRepository attachmentRepository;
    private final LinkSearchQueryMapper queryMapper;
    private final IssueRepository issueRepository;
    private final PageRepository pageRepository;
    private final PageService pageService;
    private final StoragePort storagePort;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 안전한 확장자·용량을 검증하고 UUID 키로 첨부파일을 저장한 뒤 메타데이터를 반환한다.
     */
    @Transactional
    public AttachmentResponse upload(
            Long workspaceId,
            EntityType entityType,
            Long entityId,
            Long actorId,
            String actorName,
            MultipartFile file
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        if (entityType == EntityType.ISSUE) {
            enforceIssueAttachmentLimit(workspaceId, entityId);
        } else {
            validateTargetEntityAccess(workspaceId, entityType, entityId, actorId, PagePermissionType.EDIT);
        }

        if (file == null || file.isEmpty() || file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BusinessException(ErrorCode.INVALID_FILE, "파일이 비어 있거나 최대 용량(10MB)을 초과했습니다.");
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        String extension = extractExtension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            log.warn("Rejected disallowed file upload extension: ext={}", extension);
            throw new BusinessException(ErrorCode.INVALID_FILE, "허용되지 않은 파일 확장자입니다: " + extension);
        }

        long usedBytes = attachmentRepository.sumFileSizeByWorkspaceId(workspaceId);
        if (usedBytes + file.getSize() > MAX_WORKSPACE_STORAGE_BYTES) {
            log.warn("Rejected attachment upload exceeding workspace quota: workspaceId={}, used={}, incoming={}",
                    workspaceId, usedBytes, file.getSize());
            throw new BusinessException(ErrorCode.INVALID_FILE, "워크스페이스 첨부파일 저장 용량(500MB)을 초과했습니다.");
        }

        validateMagicBytes(file, extension);

        String storageKey = workspaceId + "/" + UUID.randomUUID() + "." + extension;
        try (InputStream stream = file.getInputStream()) {
            storagePort.store(storageKey, stream);
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "파일 스트림을 읽는 데 실패했습니다.");
        }
        registerOrphanCleanupOnRollback(storageKey);

        String contentType = (file.getContentType() != null && !file.getContentType().isBlank())
                ? file.getContentType()
                : "application/octet-stream";

        AttachmentEntity saved = attachmentRepository.save(AttachmentEntity.builder()
                .workspaceId(workspaceId)
                .entityType(entityType)
                .entityId(entityId)
                .originalFilename(originalName)
                .storageKey(storageKey)
                .contentType(contentType)
                .fileSize(file.getSize())
                .uploadedBy(actorId)
                .build());

        log.info("Attachment uploaded: workspaceId={}, attachmentId={}, entityType={}, entityId={}",
                workspaceId, saved.getId(), entityType, entityId);

        return new AttachmentResponse(
                saved.getId(),
                saved.getEntityType(),
                saved.getEntityId(),
                saved.getOriginalFilename(),
                saved.getContentType(),
                saved.getFileSize(),
                saved.getUploadedBy(),
                actorName,
                saved.getCreatedAt()
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 엔티티에 연결된 첨부파일 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<AttachmentResponse> listByEntity(
            Long workspaceId,
            EntityType entityType,
            Long entityId,
            Long actorId
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        validateTargetEntityAccess(workspaceId, entityType, entityId, actorId, PagePermissionType.VIEW);
        return queryMapper.selectAttachmentsByEntity(workspaceId, entityType, entityId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 다운로드 권한(상속 ACL 포함)을 검증한 뒤 첨부파일 리소스와 메타데이터를 반환한다.
     */
    @Transactional(readOnly = true)
    public LoadedAttachment loadForDownload(Long workspaceId, Long attachmentId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        AttachmentEntity attachment = attachmentRepository.findByIdAndWorkspaceId(attachmentId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "첨부파일을 찾을 수 없습니다."));

        validateTargetEntityAccess(
                workspaceId,
                attachment.getEntityType(),
                attachment.getEntityId(),
                actorId,
                PagePermissionType.VIEW
        );

        Resource resource = storagePort.loadAsResource(attachment.getStorageKey());
        return new LoadedAttachment(attachment, resource);
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 권한을 검증한 뒤 첨부파일 메타데이터를 삭제하고 트랜잭션 커밋 후 물리 파일을 정리한다.
     */
    @Transactional
    public void deleteAttachment(Long workspaceId, Long attachmentId, Long actorId) {
        WorkspaceRole role = accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        AttachmentEntity attachment = attachmentRepository.findByIdAndWorkspaceId(attachmentId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "첨부파일을 찾을 수 없습니다."));

        validateTargetEntityAccess(
                workspaceId,
                attachment.getEntityType(),
                attachment.getEntityId(),
                actorId,
                PagePermissionType.EDIT
        );
        if (!attachment.getUploadedBy().equals(actorId) && role != WorkspaceRole.ADMIN) {
            log.warn("Attachment delete denied (not uploader or ADMIN): workspaceId={}, attachmentId={}, actorId={}",
                    workspaceId, attachmentId, actorId);
            throw new BusinessException(ErrorCode.FORBIDDEN, "업로더 본인 또는 ADMIN만 첨부파일을 삭제할 수 있습니다.");
        }

        String storageKey = attachment.getStorageKey();
        attachmentRepository.delete(attachment);
        attachmentRepository.flush();
        registerFileDeletionAfterCommit(storageKey);
        log.info("Attachment deleted: workspaceId={}, attachmentId={}, entityType={}, entityId={}",
                workspaceId, attachmentId, attachment.getEntityType(), attachment.getEntityId());
    }

    private void enforceIssueAttachmentLimit(Long workspaceId, Long issueId) {
        issueRepository.findByIdAndWorkspaceIdForUpdate(issueId, workspaceId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "대상 이슈를 찾을 수 없습니다."));

        long existingCount = attachmentRepository.countByWorkspaceIdAndEntityTypeAndEntityId(
                workspaceId, EntityType.ISSUE, issueId
        );
        if (existingCount >= MAX_ISSUE_ATTACHMENTS) {
            log.warn("Rejected attachment upload exceeding max count: workspaceId={}, issueId={}, count={}",
                    workspaceId, issueId, existingCount);
            throw new BusinessException(
                    ErrorCode.INVALID_INPUT,
                    "태스크 하나당 첨부파일은 최대 5개까지 등록할 수 있습니다."
            );
        }
    }

    private void registerOrphanCleanupOnRollback(String storageKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteStorageQuietly(storageKey);
                }
            }
        });
    }

    private void registerFileDeletionAfterCommit(String storageKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteStorageQuietly(storageKey);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteStorageQuietly(storageKey);
            }
        });
    }

    private void deleteStorageQuietly(String storageKey) {
        try {
            storagePort.delete(storageKey);
        } catch (RuntimeException ex) {
            log.warn("Failed to clean up physical attachment file: storageKey={}", storageKey, ex);
        }
    }

    private void validateTargetEntityAccess(
            Long workspaceId,
            EntityType entityType,
            Long entityId,
            Long actorId,
            PagePermissionType requiredPagePerm
    ) {
        if (entityType == EntityType.ISSUE) {
            issueRepository.findById(entityId)
                    .filter(i -> i.getWorkspaceId().equals(workspaceId) && !i.isArchived())
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "대상 이슈를 찾을 수 없습니다."));
            return;
        }
        pageRepository.findByIdAndWorkspaceIdAndArchivedFalse(entityId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "대상 페이지를 찾을 수 없습니다."));
        pageService.requirePagePermission(entityId, actorId, PagePermissionType.VIEW);
        if (requiredPagePerm == PagePermissionType.EDIT) {
            pageService.requirePagePermission(entityId, actorId, PagePermissionType.EDIT);
        }
    }

    private void validateMagicBytes(MultipartFile file, String extension) {
        byte[] header = new byte[12];
        int bytesRead;
        try (InputStream stream = file.getInputStream()) {
            bytesRead = stream.read(header);
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INVALID_FILE, "파일 시그니처를 읽을 수 없습니다.");
        }

        boolean valid = switch (extension) {
            case "png" -> bytesRead >= 8
                    && (header[0] & 0xFF) == 0x89 && header[1] == 0x50
                    && header[2] == 0x4E && header[3] == 0x47
                    && header[4] == 0x0D && header[5] == 0x0A
                    && header[6] == 0x1A && header[7] == 0x0A;
            case "jpg", "jpeg" -> bytesRead >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case "gif" -> bytesRead >= 6
                    && header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                    && header[3] == '8' && (header[4] == '7' || header[4] == '9') && header[5] == 'a';
            case "webp" -> bytesRead >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            case "pdf" -> bytesRead >= 5
                    && header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F' && header[4] == '-';
            case "zip", "docx", "xlsx", "pptx" -> bytesRead >= 4
                    && header[0] == 'P' && header[1] == 'K'
                    && ((header[2] == 0x03 && header[3] == 0x04)
                        || (header[2] == 0x05 && header[3] == 0x06)
                        || (header[2] == 0x07 && header[3] == 0x08));
            default -> true;
        };

        if (!valid) {
            log.warn("Rejected file with mismatched magic bytes: ext={}", extension);
            throw new BusinessException(ErrorCode.INVALID_FILE, "파일 내용이 확장자(" + extension + ") 형식과 일치하지 않습니다.");
        }
    }

    private String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "file.bin";
        }
        String name = raw.replace("\\", "/");
        int slashIdx = name.lastIndexOf('/');
        String base = (slashIdx >= 0) ? name.substring(slashIdx + 1) : name;
        return base.trim();
    }

    private String extractExtension(String filename) {
        int dotIdx = filename.lastIndexOf('.');
        if (dotIdx < 0 || dotIdx == filename.length() - 1) {
            return "";
        }
        return filename.substring(dotIdx + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 다운로드 시 컨트롤러로 첨부 메타데이터와 물리 리소스를 함께 전달하는 레코드.
     */
    public record LoadedAttachment(
            AttachmentEntity metadata,
            Resource resource
    ) {
    }
}
