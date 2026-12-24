package com.example.ABC.copycompliance.compliance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copycompliance.llm.LlmJsonCaller;
import com.example.ABC.copycompliance.llm.LlmOptions;

class ComplianceRewriteOnlyTest {

    private final ComplianceSemanticChecker semanticChecker = mock(ComplianceSemanticChecker.class);
    private final ComplianceRuleChecker ruleChecker = mock(ComplianceRuleChecker.class);
    private final LlmJsonCaller caller = mock(LlmJsonCaller.class);
    private final ComplianceCheckController controller =
            new ComplianceCheckController(semanticChecker, ruleChecker, caller);

    @Test
    void rewritesWithoutRunningComplianceCheck() {
        var draft = new ComplianceCheckController.CopyRewriteDraft(
                "清爽飲品", List.of("酸甜風味"), "適合日常飲用。");
        when(caller.call(anyString(), anyString(), any(LlmOptions.class),
                eq(ComplianceCheckController.CopyRewriteDraft.class),
                org.mockito.ArgumentMatchers.<Predicate<ComplianceCheckController.CopyRewriteDraft>>any()))
                .thenReturn(draft);

        var result = controller.rewriteAll(new ComplianceCheckController.CheckRequest(
                "飲品", List.of("原賣點"), "原描述", null));

        assertEquals("清爽飲品", result.title());
        assertEquals(List.of("酸甜風味"), result.bullets());
        assertEquals("適合日常飲用。", result.description());
        verify(caller, times(1)).call(anyString(), anyString(), any(LlmOptions.class),
                eq(ComplianceCheckController.CopyRewriteDraft.class),
                org.mockito.ArgumentMatchers.<Predicate<ComplianceCheckController.CopyRewriteDraft>>any());
        verifyNoInteractions(semanticChecker, ruleChecker);
    }

    @Test
    void rejectsEmptyCopyWithoutCallingLlm() {
        assertThrows(ResponseStatusException.class, () -> controller.rewriteAll(
                new ComplianceCheckController.CheckRequest("", List.of(), "", null)));
        verifyNoInteractions(caller, semanticChecker, ruleChecker);
    }
}