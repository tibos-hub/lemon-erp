package com.lemon.erp.modules.ai.controller;

import com.lemon.erp.common.result.R;
import com.lemon.erp.modules.ai.dto.AiExtractTargetView;
import com.lemon.erp.modules.ai.dto.AiFillFormRequest;
import com.lemon.erp.modules.ai.dto.AiFillFormResult;
import com.lemon.erp.modules.ai.service.AiCopilotFormService;
import com.lemon.erp.modules.ai.service.AiExtractService;
import com.lemon.erp.modules.ai.service.AiKnowledgeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数字机器人辅助接口：当前页面自然语言快速填表、能力元数据查询
 */
@RestController
@RequestMapping("/ai/copilot")
@RequiredArgsConstructor
@PreAuthorize("@ss.hasPerm('ai:chat:use')")
public class AiCopilotController {

    private final AiCopilotFormService formService;
    private final AiExtractService extractService;
    private final AiKnowledgeService knowledgeService;

    /** 当前页面通用自然语言填表 */
    @PostMapping("/fill-form")
    public R<AiFillFormResult> fillForm(@Valid @RequestBody AiFillFormRequest req) {
        return R.ok(formService.fill(req));
    }

    /** 当前用户可用的智能填单目标与已加载的知识库文档列表 */
    @GetMapping("/capabilities")
    public R<CapabilitiesView> capabilities() {
        return R.ok(new CapabilitiesView(knowledgeService.documentNames(), extractService.targets()));
    }

    public record CapabilitiesView(List<String> knowledgeDocs, List<AiExtractTargetView> extractTargets) {
    }
}
