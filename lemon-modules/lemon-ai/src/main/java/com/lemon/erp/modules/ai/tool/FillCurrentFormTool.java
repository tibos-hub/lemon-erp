package com.lemon.erp.modules.ai.tool;

import com.lemon.erp.common.exception.BizException;
import com.lemon.erp.framework.ai.AiSchema;
import com.lemon.erp.framework.ai.AiTool;
import com.lemon.erp.framework.ai.AiToolArgs;
import com.lemon.erp.framework.ai.AiToolResult;
import com.lemon.erp.framework.ai.AiUiAction;
import com.lemon.erp.modules.ai.dto.AiFillFormRequest;
import com.lemon.erp.modules.ai.dto.AiFillFormResult;
import com.lemon.erp.modules.ai.dto.AiPageContext;
import com.lemon.erp.modules.ai.service.AiChatContext;
import com.lemon.erp.modules.ai.service.AiCopilotFormService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 当前页面通用表单自动填写工具：读取当前请求上下文中前端注册的活跃表单，
 * 通过白名单校验并下发 {@link AiUiAction#TYPE_FILL_CURRENT_FORM} 指令回填页面表单，由用户核对后保存。
 */
@Component
@RequiredArgsConstructor
public class FillCurrentFormTool implements AiTool {

    private final AiCopilotFormService formService;

    @Override
    public String name() {
        return "fill_current_form";
    }

    @Override
    public String labelKey() {
        return "ai.tool.fillCurrentForm";
    }

    @Override
    public String descriptionKey() {
        return "ai.tool.fillCurrentForm.desc";
    }

    @Override
    public Map<String, Object> parameters() {
        return AiSchema.object()
                .prop("instruction", AiSchema.string("ai.tool.param.fillInstruction").maxLength(4000), false)
                .prop("fields", AiSchema.object("ai.tool.param.fillFields"), false)
                .build();
    }

    @Override
    public String permission() {
        return null;
    }

    @Override
    public Object execute(AiToolArgs args) {
        AiPageContext ctx = AiChatContext.get();
        if (ctx == null || ctx.form() == null || ctx.form().fields() == null || ctx.form().fields().isEmpty()) {
            throw new BizException("ai.error.noActiveForm");
        }
        AiPageContext.FormContext form = ctx.form();
        Map<String, Object> cleaned;
        List<String> notes = List.of();
        Object rawFieldsObj = args.raw().get("fields");
        if (rawFieldsObj instanceof Map<?, ?> rawMap && !rawMap.isEmpty()) {
            Map<String, Object> converted = new LinkedHashMap<>();
            rawMap.forEach((k, v) -> {
                if (k != null) {
                    converted.put(String.valueOf(k), v);
                }
            });
            cleaned = formService.sanitizeFields(converted, form.fields());
        } else {
            String instruction = args.getString("instruction");
            if (!StringUtils.hasText(instruction)) {
                throw new BizException("ai.error.fillFormEmpty");
            }
            AiFillFormResult res = formService.fill(new AiFillFormRequest(instruction, form));
            cleaned = res.fields();
            notes = res.notes();
        }
        if (cleaned.isEmpty()) {
            throw new BizException("ai.error.fillFormNoMatchedFields");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("form", form.key());
        payload.put("fields", cleaned);
        payload.put("notes", notes);

        String title = StringUtils.hasText(form.title()) ? form.title() : form.key();
        AiUiAction action = AiUiAction.fillCurrentForm(ctx.route(), title, form.key(), payload, true);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("form", form.key());
        summary.put("title", title);
        summary.put("filledFields", cleaned);
        summary.put("notes", notes);
        return AiToolResult.withAction(summary, action);
    }
}
