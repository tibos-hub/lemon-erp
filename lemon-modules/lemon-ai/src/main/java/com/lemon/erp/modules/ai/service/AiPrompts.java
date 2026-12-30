package com.lemon.erp.modules.ai.service;

import com.lemon.erp.common.i18n.Messages;
import com.lemon.erp.framework.org.UserLookup;
import com.lemon.erp.framework.security.LoginUser;
import com.lemon.erp.framework.security.SecurityUtils;
import com.lemon.erp.framework.tenant.TenantContext;
import com.lemon.erp.modules.ai.dto.AiPageContext;
import com.lemon.erp.modules.ai.mapper.AiConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 给模型的系统提示（消息键在 ai.properties 中，按当前用户语言生成），
 * 自动注入分层 Markdown 软件概览（L0）及当前页面/活跃表单上下文，切换任意模型即刻生效
 */
@Component
@RequiredArgsConstructor
public class AiPrompts {

    private final AiConfigMapper configMapper;
    private final UserLookup userLookup;
    private final AiKnowledgeService knowledgeService;

    public String chatSystem(boolean hasTools) {
        return chatSystem(hasTools, null);
    }

    /**
     * 数字机器人系统提示：身份、业务数据守则、L0 软件知识记忆、工具使用策略、当前页面与表单上下文
     *
     * @param hasTools    当前用户是否有可用工具
     * @param pageContext 当前前端页面上下文（可选）
     */
    public String chatSystem(boolean hasTools, AiPageContext pageContext) {
        LocalDate today = LocalDate.now();
        String weekday = today.getDayOfWeek().getDisplayName(TextStyle.FULL, Messages.locale());
        String tenant = configMapper.selectTenantName(TenantContext.currentOrPlatform());
        LoginUser user = SecurityUtils.getLoginUser();
        String name = userLookup.nameOf(user.userId());
        StringBuilder sb = new StringBuilder();
        sb.append(Messages.get("ai.prompt.chatSystem", today, weekday, tenant == null ? "" : tenant,
                name == null ? user.username() : name, Messages.get("ai.prompt.language")));
        sb.append('\n').append(Messages.get(hasTools ? "ai.prompt.chatTools" : "ai.prompt.chatNoTools"));
        sb.append('\n').append(Messages.get("ai.prompt.copilotGuide"));

        String overview = knowledgeService.overview();
        if (StringUtils.hasText(overview)) {
            sb.append("\n\n").append(Messages.get("ai.prompt.knowledgeHeader")).append('\n').append(overview);
        }
        if (pageContext != null && (StringUtils.hasText(pageContext.route()) || StringUtils.hasText(pageContext.title()) || pageContext.form() != null)) {
            sb.append("\n\n").append(Messages.get("ai.prompt.pageContextHeader",
                    pageContext.route() == null ? "" : pageContext.route(),
                    pageContext.title() == null ? "" : pageContext.title()));
            AiPageContext.FormContext form = pageContext.form();
            if (form != null && form.fields() != null && !form.fields().isEmpty()) {
                sb.append('\n').append(Messages.get("ai.prompt.pageFormHeader",
                        form.key() == null ? "" : form.key(),
                        form.title() == null ? "" : form.title(),
                        form.open() ? "OPEN" : "CLOSED"));
                for (AiPageContext.FieldSpec f : form.fields()) {
                    if (f == null || !StringUtils.hasText(f.name())) {
                        continue;
                    }
                    sb.append("\n- ").append(f.name())
                            .append(" (").append(f.label() == null ? "" : f.label())
                            .append(", ").append(f.type() == null ? "string" : f.type());
                    if (f.required()) {
                        sb.append(", required");
                    }
                    if (f.options() != null && !f.options().isEmpty()) {
                        sb.append(", options: ").append(formatOptions(f.options()));
                    }
                    sb.append(')');
                }
            }
        }
        return sb.toString();
    }

    private static String formatOptions(List<AiPageContext.OptionSpec> options) {
        return options.stream()
                .filter(o -> o != null && StringUtils.hasText(o.value()))
                .limit(20)
                .map(o -> o.value() + "=" + (o.label() == null ? o.value() : o.label()))
                .collect(Collectors.joining(", "));
    }
}
