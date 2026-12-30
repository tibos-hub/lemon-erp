package com.lemon.erp.modules.system.ai;

import com.lemon.erp.framework.ai.AiMenuCatalogProvider;
import com.lemon.erp.modules.system.entity.SysMenu;
import com.lemon.erp.modules.system.model.MenuType;
import com.lemon.erp.modules.system.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于 {@link AuthService#currentUserMenus()} 为数字机器人提供当前用户有权访问的页面清单
 */
@Component
@RequiredArgsConstructor
public class SysAiMenuCatalogProvider implements AiMenuCatalogProvider {

    private final AuthService authService;

    @Override
    public List<MenuEntry> currentUserPages() {
        List<SysMenu> tree = authService.currentUserMenus();
        List<MenuEntry> out = new ArrayList<>();
        flatten(tree, "", "", "", out);
        return out;
    }

    private static void flatten(List<SysMenu> nodes, String parentPath, String moduleName, String groupName, List<MenuEntry> out) {
        if (nodes == null || nodes.isEmpty()) {
            return;
        }
        for (SysMenu m : nodes) {
            String fullPath = joinPath(parentPath, m.getPath());
            String nextModule = moduleName.isEmpty() ? safe(m.getName()) : moduleName;
            String nextGroup = moduleName.isEmpty() ? "" : (m.getType() == MenuType.M ? safe(m.getName()) : groupName);
            if (m.getType() == MenuType.C && !fullPath.isEmpty()) {
                out.add(new MenuEntry(m.getId(), nextModule, groupName, safe(m.getName()), fullPath, safe(m.getPerms())));
            }
            if (m.getChildren() != null && !m.getChildren().isEmpty()) {
                flatten(m.getChildren(), fullPath, nextModule, nextGroup, out);
            }
        }
    }

    private static String joinPath(String parent, String child) {
        String p = parent == null ? "" : parent.trim();
        String c = child == null ? "" : child.trim();
        if (c.isEmpty()) {
            return p;
        }
        if (c.startsWith("/")) {
            return c;
        }
        if (p.isEmpty()) {
            return "/" + c;
        }
        return (p.endsWith("/") ? p : p + "/") + c;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
