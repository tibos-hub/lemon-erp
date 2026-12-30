package com.lemon.erp.framework.ai;

import java.util.List;

/**
 * 当前登录用户可见页面菜单目录（SPI，由 system 模块实现，ai 模块消费），用于数字机器人了解系统页面并自动导航。
 */
public interface AiMenuCatalogProvider {

    /** 当前用户有权访问的全部页面（拍平后的可导航路由列表） */
    List<MenuEntry> currentUserPages();

    /**
     * 可导航页面条目
     *
     * @param id     菜单 ID
     * @param module 所属一级模块名称
     * @param group  所属二级分组名称（无分组时为空串）
     * @param title  页面名称
     * @param path   前端完整路由路径，如 {@code /scm/purchase}
     * @param perms  对应权限标识
     */
    record MenuEntry(Long id, String module, String group, String title, String path, String perms) {
    }
}
