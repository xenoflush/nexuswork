package com.nexuswork.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: TipTap JSON AST 화이트리스트 검증(XSS 스킴 차단), 평문 추출 및 이슈 임베드 참조 파싱을 검증한다.
 */
class TipTapAstValidatorTest {

    private final TipTapAstValidator validator = new TipTapAstValidator(new ObjectMapper());

    @Test
    void validateAndExtract_extractsPlainTextAndReferencesFromValidAst() {
        String docJson = """
                {
                  "type": "doc",
                  "content": [
                    {
                      "type": "paragraph",
                      "content": [
                        {"type": "text", "text": "결제 모듈 "},
                        {
                          "type": "text",
                          "text": "가이드",
                          "marks": [{"type": "link", "attrs": {"href": "https://docs.nexuswork.local/pay"}}]
                        },
                        {"type": "mention", "attrs": {"userId": 7, "label": "@김아키"}}
                      ]
                    },
                    {"type": "workIssueEmbed", "attrs": {"issueKey": "nexus-12", "title": "재시도 적용"}},
                    {"type": "pageLink", "attrs": {"pageId": 44, "title": "런북"}}
                  ]
                }
                """;

        ValidatedTipTapContent result = validator.validateAndExtract(docJson);

        assertThat(result.plainText()).contains("결제 모듈 가이드", "@김아키", "NEXUS-12", "런북");
        assertThat(result.embeddedIssueKeys()).containsExactly("NEXUS-12");
        assertThat(result.linkedPageIds()).containsExactly(44L);
        assertThat(result.mentionedUserIds()).containsExactly(7L);
    }

    @Test
    void validateAndExtract_blocksJavascriptHrefAndDisallowedNodes() {
        String xssLinkDoc = """
                {
                  "type": "doc",
                  "content": [{
                    "type": "paragraph",
                    "content": [{
                      "type": "text",
                      "text": "click",
                      "marks": [{"type": "link", "attrs": {"href": "javascript:alert(1)"}}]
                    }]
                  }]
                }
                """;
        assertThatThrownBy(() -> validator.validateAndExtract(xssLinkDoc))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNSAFE_CONTENT);

        String scriptNodeDoc = """
                {
                  "type": "doc",
                  "content": [{"type": "script", "content": []}]
                }
                """;
        assertThatThrownBy(() -> validator.validateAndExtract(scriptNodeDoc))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNSAFE_CONTENT);
    }

    @Test
    void appendIssueEmbed_appendsIssueNodeCleanly() {
        String updated = validator.appendIssueEmbed(TipTapAstValidator.EMPTY_DOC_JSON, "NEXUS-99", "보안 패치");
        ValidatedTipTapContent extracted = validator.validateAndExtract(updated);

        assertThat(extracted.embeddedIssueKeys()).containsExactly("NEXUS-99");
    }
}
