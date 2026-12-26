package com.nexuswork.common.util;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: TipTap JSON AST의 노드·마크 화이트리스트를 검증해 Stored XSS를 차단하고 평문 및 교차 참조를 추출한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TipTapAstValidator {

    public static final String EMPTY_DOC_JSON = "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}";

    private static final int MAX_DEPTH = 32;
    private static final int MAX_NODES = 20_000;

    private static final Set<String> ALLOWED_NODES = Set.of(
            "doc", "paragraph", "heading", "bulletList", "orderedList", "listItem",
            "taskList", "taskItem", "blockquote", "codeBlock", "horizontalRule",
            "table", "tableRow", "tableHeader", "tableCell", "callout",
            "workIssueEmbed", "pageLink", "mention", "hardBreak", "text"
    );

    private static final Set<String> ALLOWED_MARKS = Set.of(
            "bold", "italic", "strike", "code", "link", "underline", "highlight"
    );

    private final ObjectMapper objectMapper;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 입력된 TipTap JSON 문자열의 구조적 안전성을 검증하고 정규화된 JSON, 평문, 링크 참조를 반환한다.
     */
    public ValidatedTipTapContent validateAndExtract(String rawJson) {
        String source = (rawJson == null || rawJson.isBlank()) ? EMPTY_DOC_JSON : rawJson;
        JsonNode root;
        try {
            root = objectMapper.readTree(source);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "유효하지 않은 JSON 문서 형식입니다.");
        }

        if (!root.isObject() || !"doc".equals(root.path("type").asText())) {
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "문서 루트 타입은 'doc'이어야 합니다.");
        }

        StringBuilder plainTextBuilder = new StringBuilder();
        Set<String> embeddedIssueKeys = new LinkedHashSet<>();
        Set<Long> linkedPageIds = new LinkedHashSet<>();
        Set<Long> mentionedUserIds = new LinkedHashSet<>();
        int[] nodeCounter = new int[]{0};

        traverseNode(root, 0, nodeCounter, plainTextBuilder, embeddedIssueKeys, linkedPageIds, mentionedUserIds);

        String normalizedJson;
        try {
            normalizedJson = objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "문서 직렬화에 실패했습니다.");
        }

        String plainText = plainTextBuilder.toString().trim().replaceAll("\\s+", " ");
        return new ValidatedTipTapContent(
                normalizedJson,
                plainText,
                Set.copyOf(embeddedIssueKeys),
                Set.copyOf(linkedPageIds),
                Set.copyOf(mentionedUserIds)
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 기존 문서 AST 끝에 작업 이슈 임베드 노드를 안전하게 추가한 새 JSON 문자열을 생성한다.
     */
    public String appendIssueEmbed(String existingJson, String issueKey, String issueTitle) {
        String source = (existingJson == null || existingJson.isBlank()) ? EMPTY_DOC_JSON : existingJson;
        try {
            JsonNode root = objectMapper.readTree(source);
            if (!(root instanceof ObjectNode docObj)) {
                throw new BusinessException(ErrorCode.UNSAFE_CONTENT);
            }
            ArrayNode contentArray;
            if (docObj.has("content") && docObj.get("content") instanceof ArrayNode existingArr) {
                contentArray = existingArr;
            } else {
                contentArray = objectMapper.createArrayNode();
                docObj.set("content", contentArray);
            }

            ObjectNode embedNode = objectMapper.createObjectNode();
            embedNode.put("type", "workIssueEmbed");
            ObjectNode attrs = objectMapper.createObjectNode();
            attrs.put("issueKey", issueKey);
            attrs.put("title", issueTitle != null ? issueTitle : issueKey);
            embedNode.set("attrs", attrs);
            contentArray.add(embedNode);

            return objectMapper.writeValueAsString(docObj);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "이슈 임베드 추가 중 문서 파싱에 실패했습니다.");
        }
    }

    private void traverseNode(
            JsonNode node,
            int depth,
            int[] nodeCounter,
            StringBuilder plainTextBuilder,
            Set<String> embeddedIssueKeys,
            Set<Long> linkedPageIds,
            Set<Long> mentionedUserIds
    ) {
        if (depth > MAX_DEPTH) {
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "문서 중첩 깊이가 최대 허용치를 초과했습니다.");
        }
        nodeCounter[0]++;
        if (nodeCounter[0] > MAX_NODES) {
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "문서 노드 수가 최대 허용치를 초과했습니다.");
        }
        if (!node.isObject()) {
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "문서 노드는 JSON 객체여야 합니다.");
        }

        String type = node.path("type").asText("");
        if (!ALLOWED_NODES.contains(type)) {
            log.warn("Rejected disallowed TipTap node type: {}", type);
            throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "허용되지 않은 문서 노드 타입입니다: " + type);
        }

        validateMarks(node.path("marks"));
        extractNodeSemantics(node, type, plainTextBuilder, embeddedIssueKeys, linkedPageIds, mentionedUserIds);

        JsonNode children = node.path("content");
        if (children.isArray()) {
            for (JsonNode child : children) {
                traverseNode(child, depth + 1, nodeCounter, plainTextBuilder,
                        embeddedIssueKeys, linkedPageIds, mentionedUserIds);
            }
            if (isBlockSeparator(type)) {
                plainTextBuilder.append(' ');
            }
        }
    }

    private void validateMarks(JsonNode marksNode) {
        if (!marksNode.isArray()) {
            return;
        }
        for (JsonNode mark : marksNode) {
            String markType = mark.path("type").asText("");
            if (!ALLOWED_MARKS.contains(markType)) {
                throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "허용되지 않은 텍스트 마크입니다: " + markType);
            }
            if ("link".equals(markType)) {
                String href = mark.path("attrs").path("href").asText("").trim();
                if (!isSafeHref(href)) {
                    log.warn("Rejected unsafe href scheme in TipTap link mark");
                    throw new BusinessException(ErrorCode.UNSAFE_CONTENT, "허용되지 않은 링크 URL 스킴입니다.");
                }
            }
        }
    }

    private void extractNodeSemantics(
            JsonNode node,
            String type,
            StringBuilder plainTextBuilder,
            Set<String> embeddedIssueKeys,
            Set<Long> linkedPageIds,
            Set<Long> mentionedUserIds
    ) {
        if ("text".equals(type)) {
            plainTextBuilder.append(node.path("text").asText(""));
            return;
        }
        JsonNode attrs = node.path("attrs");
        if ("workIssueEmbed".equals(type)) {
            String key = attrs.path("issueKey").asText("").trim().toUpperCase(Locale.ROOT);
            if (!key.isEmpty()) {
                embeddedIssueKeys.add(key);
                plainTextBuilder.append(' ').append(key).append(' ');
            }
            return;
        }
        if ("pageLink".equals(type)) {
            long targetPageId = attrs.path("pageId").asLong(0L);
            if (targetPageId > 0L) {
                linkedPageIds.add(targetPageId);
            }
            String title = attrs.path("title").asText("");
            if (!title.isEmpty()) {
                plainTextBuilder.append(' ').append(title).append(' ');
            }
            return;
        }
        if ("mention".equals(type)) {
            long userId = attrs.path("userId").asLong(0L);
            if (userId > 0L) {
                mentionedUserIds.add(userId);
            }
            String label = attrs.path("label").asText("");
            if (!label.isEmpty()) {
                plainTextBuilder.append(' ').append(label).append(' ');
            }
        }
    }

    private boolean isSafeHref(String href) {
        if (href.isEmpty()) {
            return false;
        }
        String lower = href.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return true;
        }
        return lower.startsWith("/") && !lower.startsWith("//");
    }

    private boolean isBlockSeparator(String type) {
        return "paragraph".equals(type) || "heading".equals(type)
                || "listItem".equals(type) || "taskItem".equals(type)
                || "tableCell".equals(type) || "tableHeader".equals(type)
                || "callout".equals(type) || "blockquote".equals(type);
    }
}
