package com.lemon.erp.modules.ai.tool;

import com.lemon.erp.framework.ai.AiMenuCatalogProvider;
import com.lemon.erp.framework.ai.AiSchema;
import com.lemon.erp.framework.ai.AiTool;
import com.lemon.erp.framework.ai.AiToolArgs;
import com.lemon.erp.framework.ai.AiToolResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 查询当前用户有权访问的系统菜单与路由路径（权限隔离）
 */
@Component
@RequiredArgsConstructor
public class ListMyMenusTool implements AiTool {

    private final ObjectProvider<AiMenuCatalogProvider> catalogProvider;

    @Override
    public String name() {
        return "list_my_menus";
    }

    @Override
    public String labelKey() {
        return "ai.tool.listMenus";
    }

    @Override
    public String descriptionKey() {
        return "ai.tool.listMenus.desc";
    }

    @Override
    public Map<String, Object> parameters() {
        return AiSchema.object()
                .prop("keyword", AiSchema.string("ai.tool.param.menuKeyword").maxLength(100), false)
                .build();
    }

    @Override
    public String permission() {
        return null;
    }

    @Override
    public Object execute(AiToolArgs args) {
        AiMenuCatalogProvider provider = catalogProvider.getIfAvailable();
        if (provider == null) {
            return AiToolResult.rows(List.of(), 0L);
        }
        List<AiMenuCatalogProvider.MenuEntry> all = provider.currentUserPages();
        String kw = args.getString("keyword");
        if (!StringUtils.hasText(kw)) {
            return AiToolResult.rows(all, (long) all.size());
        }
        String lower = kw.toLowerCase(Locale.ROOT);
        List<AiMenuCatalogProvider.MenuEntry> matched = all.stream()
                .filter(e -> contains(e.title(), lower) || contains(e.module(), lower)
                        || contains(e.group(), lower) || contains(e.path(), lower))
                .toList();
        return AiToolResult.rows(matched, (long) matched.size());
    }

    private static boolean contains(String text, String needle) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(needle);
    }
}
