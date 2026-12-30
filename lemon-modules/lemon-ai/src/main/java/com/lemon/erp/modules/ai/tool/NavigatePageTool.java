package com.lemon.erp.modules.ai.tool;

import com.lemon.erp.common.exception.BizException;
import com.lemon.erp.common.i18n.Messages;
import com.lemon.erp.framework.ai.AiMenuCatalogProvider;
import com.lemon.erp.framework.ai.AiSchema;
import com.lemon.erp.framework.ai.AiTool;
import com.lemon.erp.framework.ai.AiToolArgs;
import com.lemon.erp.framework.ai.AiToolResult;
import com.lemon.erp.framework.ai.AiUiAction;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 导航工具：校验当前用户权限后，向前端下发 {@link AiUiAction#TYPE_NAVIGATE} 指令自动跳转到目标页面
 */
@Component
@RequiredArgsConstructor
public class NavigatePageTool implements AiTool {

    private static final Set<String> BUILTIN_ROUTES = Set.of("/dashboard", "/profile", "/messages", "/notices");

    private final ObjectProvider<AiMenuCatalogProvider> catalogProvider;

    @Override
    public String name() {
        return "navigate_page";
    }

    @Override
    public String labelKey() {
        return "ai.tool.navigatePage";
    }

    @Override
    public String descriptionKey() {
        return "ai.tool.navigatePage.desc";
    }

    @Override
    public Map<String, Object> parameters() {
        return AiSchema.object()
                .prop("path", AiSchema.string("ai.tool.param.path").maxLength(128), false)
                .prop("pageName", AiSchema.string("ai.tool.param.pageName").maxLength(100), false)
                .prop("auto", AiSchema.bool("ai.tool.param.autoNavigate"), false)
                .build();
    }

    @Override
    public String permission() {
        return null;
    }

    @Override
    public Object execute(AiToolArgs args) {
        String path = args.getString("path");
        String pageName = args.getString("pageName");
        boolean auto = !Boolean.FALSE.equals(args.getBoolean("auto"));
        if (!StringUtils.hasText(path) && !StringUtils.hasText(pageName)) {
            throw new BizException("ai.error.navigateTargetRequired");
        }
        AiMenuCatalogProvider provider = catalogProvider.getIfAvailable();
        List<AiMenuCatalogProvider.MenuEntry> pages = provider == null ? List.of() : provider.currentUserPages();

        AiMenuCatalogProvider.MenuEntry matched = findMatch(pages, path, pageName);
        if (matched == null) {
            if (StringUtils.hasText(path) && BUILTIN_ROUTES.contains(path.trim())) {
                String p = path.trim();
                String title = StringUtils.hasText(pageName) ? pageName : p;
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("navigated", true);
                data.put("path", p);
                data.put("title", title);
                return AiToolResult.withAction(data, AiUiAction.navigate(p, title, null, auto));
            }
            throw new BizException("ai.error.navigateNotAllowed", StringUtils.hasText(pageName) ? pageName : path);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("navigated", true);
        data.put("module", matched.module());
        data.put("group", matched.group());
        data.put("title", matched.title());
        data.put("path", matched.path());
        data.put("hint", Messages.get("ai.text.navigatedTo", matched.title()));
        return AiToolResult.withAction(data, AiUiAction.navigate(matched.path(), matched.title(), null, auto));
    }

    private static AiMenuCatalogProvider.MenuEntry findMatch(List<AiMenuCatalogProvider.MenuEntry> pages, String path, String pageName) {
        if (StringUtils.hasText(path)) {
            String normalized = path.trim().startsWith("/") ? path.trim() : "/" + path.trim();
            for (AiMenuCatalogProvider.MenuEntry e : pages) {
                if (normalized.equalsIgnoreCase(e.path())) {
                    return e;
                }
            }
        }
        if (StringUtils.hasText(pageName)) {
            String target = pageName.trim().toLowerCase(Locale.ROOT);
            for (AiMenuCatalogProvider.MenuEntry e : pages) {
                if (e.title() != null && e.title().toLowerCase(Locale.ROOT).equals(target)) {
                    return e;
                }
            }
            for (AiMenuCatalogProvider.MenuEntry e : pages) {
                if (e.title() != null && e.title().toLowerCase(Locale.ROOT).contains(target)) {
                    return e;
                }
            }
            for (AiMenuCatalogProvider.MenuEntry e : pages) {
                String combined = (e.module() + " " + e.group() + " " + e.title()).toLowerCase(Locale.ROOT);
                if (combined.contains(target)) {
                    return e;
                }
            }
        }
        return null;
    }
}
