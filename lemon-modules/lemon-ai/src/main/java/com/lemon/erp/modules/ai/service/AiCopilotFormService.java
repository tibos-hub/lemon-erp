package com.lemon.erp.modules.ai.service;

import com.lemon.erp.common.exception.BizException;
import com.lemon.erp.common.i18n.Messages;
import com.lemon.erp.modules.ai.client.LlmJsonResult;
import com.lemon.erp.modules.ai.client.LlmMessage;
import com.lemon.erp.modules.ai.client.LlmRequest;
import com.lemon.erp.modules.ai.dto.AiFillFormRequest;
import com.lemon.erp.modules.ai.dto.AiFillFormResult;
import com.lemon.erp.modules.ai.dto.AiPageContext;
import com.lemon.erp.modules.ai.model.AiFeature;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通用当前页面自然语言填表服务：根据前端注册的表单元数据（字段名、标签、类型、枚举选项），
 * 将自然语言指令转换为白名单字段 JSON，不直接保存数据库，由前端回填到当前表单供用户核对后保存。
 */
@Service
@RequiredArgsConstructor
public class AiCopilotFormService {

    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };

    private final AiModelService modelService;
    private final ObjectMapper objectMapper;

    public AiFillFormResult fill(AiFillFormRequest req) {
        AiPageContext.FormContext form = req.form();
        if (form == null || form.fields() == null || form.fields().isEmpty()) {
            throw new BizException("ai.error.formContextEmpty");
        }
        modelService.requireAvailable(AiFeature.CHAT);
        Map<String, Object> schema = buildResponseSchema(form.fields());
        String formTitle = StringUtils.hasText(form.title()) ? form.title() : form.key();
        String systemPrompt = Messages.get("ai.prompt.fillFormSystem", formTitle, LocalDate.now(), Messages.get("ai.prompt.language"));
        StringBuilder userText = new StringBuilder();
        userText.append(Messages.get("ai.prompt.fillFormInstruction")).append('\n').append(req.instruction().trim());
        if (form.values() != null && !form.values().isEmpty()) {
            userText.append("\n\n").append(Messages.get("ai.prompt.fillFormCurrentValues")).append('\n')
                    .append(objectMapper.writeValueAsString(form.values()));
        }
        LlmJsonResult res = modelService.chatJson(
                AiFeature.CHAT,
                LlmRequest.of(List.of(LlmMessage.system(systemPrompt), LlmMessage.user(userText.toString()))),
                schema);
        JsonNode root = res.value();
        Map<String, Object> rawFields = root.has("fields") && root.get("fields").isObject()
                ? objectMapper.convertValue(root.get("fields"), MAP)
                : Map.of();
        Map<String, Object> cleaned = sanitizeFields(rawFields, form.fields());
        List<String> notes = new ArrayList<>();
        if (root.has("notes") && root.get("notes").isArray()) {
            for (JsonNode n : root.get("notes")) {
                if (n.isString() && !n.asString().isBlank()) {
                    notes.add(n.asString().trim());
                }
            }
        }
        return new AiFillFormResult(form.key(), cleaned, notes, res.usage().promptTokens(), res.usage().completionTokens());
    }

    /** 校验并清洗任意字段映射（同时供 FillCurrentFormTool 使用） */
    public Map<String, Object> sanitizeFields(Map<String, Object> raw, List<AiPageContext.FieldSpec> specs) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty() || specs == null || specs.isEmpty()) {
            return out;
        }
        Map<String, AiPageContext.FieldSpec> byName = new LinkedHashMap<>();
        for (AiPageContext.FieldSpec spec : specs) {
            if (spec != null && StringUtils.hasText(spec.name())) {
                byName.put(spec.name(), spec);
            }
        }
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            AiPageContext.FieldSpec spec = byName.get(e.getKey());
            if (spec == null || e.getValue() == null) {
                continue;
            }
            Object coerced = coerce(e.getValue(), spec);
            if (coerced != null) {
                out.put(spec.name(), coerced);
            }
        }
        return out;
    }

    private static Map<String, Object> buildResponseSchema(List<AiPageContext.FieldSpec> specs) {
        Map<String, Object> fieldProps = new LinkedHashMap<>();
        for (AiPageContext.FieldSpec f : specs) {
            if (f == null || !StringUtils.hasText(f.name())) {
                continue;
            }
            Map<String, Object> prop = new LinkedHashMap<>();
            String type = normalizeType(f.type());
            prop.put("type", List.of(type, "null"));
            StringBuilder desc = new StringBuilder();
            if (StringUtils.hasText(f.label())) {
                desc.append(f.label());
            }
            if (StringUtils.hasText(f.description())) {
                if (!desc.isEmpty()) {
                    desc.append(" - ");
                }
                desc.append(f.description());
            }
            if (f.options() != null && !f.options().isEmpty()) {
                List<String> enumValues = new ArrayList<>();
                List<String> pairs = new ArrayList<>();
                for (AiPageContext.OptionSpec opt : f.options()) {
                    if (opt != null && StringUtils.hasText(opt.value())) {
                        enumValues.add(opt.value());
                        pairs.add(opt.value() + "=" + (opt.label() == null ? opt.value() : opt.label()));
                    }
                }
                if (!enumValues.isEmpty()) {
                    prop.put("enum", enumValues);
                    desc.append(" [").append(String.join(", ", pairs)).append(']');
                }
            }
            if ("date".equalsIgnoreCase(f.type())) {
                prop.put("format", "date");
            }
            if (!desc.isEmpty()) {
                prop.put("description", desc.toString());
            }
            fieldProps.put(f.name(), prop);
        }
        Map<String, Object> fieldsObj = new LinkedHashMap<>();
        fieldsObj.put("type", "object");
        fieldsObj.put("description", Messages.get("ai.prompt.fillFormFieldsDesc"));
        fieldsObj.put("properties", fieldProps);

        Map<String, Object> noteItem = new LinkedHashMap<>();
        noteItem.put("type", "string");
        Map<String, Object> notesArr = new LinkedHashMap<>();
        notesArr.put("type", "array");
        notesArr.put("description", Messages.get("ai.prompt.fillFormNotesDesc"));
        notesArr.put("items", noteItem);
        notesArr.put("maxItems", 10);

        Map<String, Object> rootProps = new LinkedHashMap<>();
        rootProps.put("fields", fieldsObj);
        rootProps.put("notes", notesArr);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "object");
        root.put("properties", rootProps);
        root.put("required", List.of("fields"));
        return root;
    }

    private static String normalizeType(String type) {
        if (type == null) {
            return "string";
        }
        return switch (type.toLowerCase()) {
            case "integer", "int" -> "integer";
            case "number", "decimal", "float", "double" -> "number";
            case "boolean", "bool" -> "boolean";
            default -> "string";
        };
    }

    private static Object coerce(Object value, AiPageContext.FieldSpec spec) {
        if (spec.options() != null && !spec.options().isEmpty()) {
            String text = String.valueOf(value).trim();
            for (AiPageContext.OptionSpec opt : spec.options()) {
                if (opt != null && opt.value() != null && opt.value().equalsIgnoreCase(text)) {
                    return opt.value();
                }
            }
            for (AiPageContext.OptionSpec opt : spec.options()) {
                if (opt != null && opt.label() != null && opt.label().equalsIgnoreCase(text)) {
                    return opt.value();
                }
            }
            return null;
        }
        String type = normalizeType(spec.type());
        return switch (type) {
            case "integer" -> {
                if (value instanceof Number n) {
                    yield n.longValue();
                }
                try {
                    yield Long.parseLong(String.valueOf(value).trim());
                } catch (NumberFormatException e) {
                    yield null;
                }
            }
            case "number" -> {
                if (value instanceof Number n) {
                    yield n;
                }
                try {
                    yield new BigDecimal(String.valueOf(value).trim());
                } catch (NumberFormatException e) {
                    yield null;
                }
            }
            case "boolean" -> value instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(value).trim());
            default -> {
                String s = String.valueOf(value).trim();
                yield s.isEmpty() ? null : s;
            }
        };
    }
}
