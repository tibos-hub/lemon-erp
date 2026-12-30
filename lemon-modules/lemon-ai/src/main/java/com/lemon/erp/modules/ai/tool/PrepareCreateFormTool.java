package com.lemon.erp.modules.ai.tool;

import com.lemon.erp.common.exception.BizException;
import com.lemon.erp.framework.ai.AiExtractTarget;
import com.lemon.erp.framework.ai.AiSchema;
import com.lemon.erp.framework.ai.AiTool;
import com.lemon.erp.framework.ai.AiToolArgs;
import com.lemon.erp.framework.ai.AiToolResult;
import com.lemon.erp.framework.ai.AiUiAction;
import com.lemon.erp.modules.ai.dto.AiExtractResult;
import com.lemon.erp.modules.ai.dto.AiPageContext;
import com.lemon.erp.modules.ai.registry.AiExtractRegistry;
import com.lemon.erp.modules.ai.service.AiChatContext;
import com.lemon.erp.modules.ai.service.AiExtractService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 业务单据自然语言预填工具：复用 {@link AiExtractService} 将自然语言转为带主数据 ID 匹配的预填草稿，
 * 并通过 {@link AiUiAction#TYPE_OPEN_CREATE_PREFILL} 指令通知前端跳页（或原地）弹出新增表单。
 */
@Component
@RequiredArgsConstructor
public class PrepareCreateFormTool implements AiTool {

    private final AiExtractRegistry extractRegistry;
    private final AiExtractService extractService;

    @Override
    public String name() {
        return "prepare_create_form";
    }

    @Override
    public String labelKey() {
        return "ai.tool.prepareCreateForm";
    }

    @Override
    public String descriptionKey() {
        return "ai.tool.prepareCreateForm.desc";
    }

    @Override
    public Map<String, Object> parameters() {
        List<AiExtractTarget> targets = extractRegistry.available();
        AiSchema targetSchema = targets.isEmpty()
                ? AiSchema.string("ai.tool.param.targetKey").maxLength(64)
                : AiSchema.enumOf("ai.tool.param.targetKey", targets.stream().map(AiExtractTarget::key).toArray(String[]::new));
        return AiSchema.object()
                .prop("targetKey", targetSchema, false)
                .prop("text", AiSchema.string("ai.tool.param.extractText").maxLength(4000), true)
                .build();
    }

    @Override
    public String permission() {
        return "ai:extract:use";
    }

    @Override
    public Object execute(AiToolArgs args) {
        String text = args.getString("text");
        if (!StringUtils.hasText(text)) {
            throw new BizException("ai.error.extractEmpty");
        }
        String targetKey = resolveTargetKey(args.getString("targetKey"));
        AiExtractResult result = extractService.extract(targetKey, text, null);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("target", result.target());
        summary.put("label", result.label());
        summary.put("route", result.route());
        summary.put("form", result.form());
        summary.put("warningsCount", result.warnings() == null ? 0 : result.warnings().size());
        summary.put("warnings", result.warnings());
        summary.put("prefilled", true);

        AiUiAction action = AiUiAction.openCreatePrefill(result.route(), result.label(), result.form(), result, true);
        return AiToolResult.withAction(summary, action);
    }

    private String resolveTargetKey(String explicitKey) {
        if (StringUtils.hasText(explicitKey)) {
            return explicitKey.trim();
        }
        AiPageContext ctx = AiChatContext.get();
        if (ctx != null && StringUtils.hasText(ctx.route())) {
            String route = ctx.route().trim();
            for (AiExtractTarget t : extractRegistry.available()) {
                if (route.equalsIgnoreCase(t.route())) {
                    return t.key();
                }
            }
        }
        throw new BizException("ai.error.extractTargetRequired");
    }
}
