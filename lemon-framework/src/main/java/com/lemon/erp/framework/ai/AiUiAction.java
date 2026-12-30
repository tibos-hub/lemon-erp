package com.lemon.erp.framework.ai;

import java.util.Map;

/**
 * 数字机器人通过 SSE {@code action} 事件下发给前端执行的界面动作指令。
 *
 * @param type    动作类型：NAVIGATE（跳转页面）、OPEN_CREATE_PREFILL（跳页或原地预填新建单据）、FILL_CURRENT_FORM（填写当前页面表单）
 * @param path    目标路由路径，如 {@code /scm/purchase}
 * @param title   展示给用户的页面或表单标题
 * @param form    表单标识（OPEN_CREATE_PREFILL / FILL_CURRENT_FORM 使用）
 * @param query   跳转时的 URL 查询参数（可选）
 * @param payload 附带结构化载荷（如预填数据或字段映射）
 * @param auto    前端收到后是否自动执行（true 自动执行，false 仅显示动作按钮由用户点击）
 */
public record AiUiAction(
        String type,
        String path,
        String title,
        String form,
        Map<String, Object> query,
        Object payload,
        boolean auto
) {

    public static final String TYPE_NAVIGATE = "NAVIGATE";
    public static final String TYPE_OPEN_CREATE_PREFILL = "OPEN_CREATE_PREFILL";
    public static final String TYPE_FILL_CURRENT_FORM = "FILL_CURRENT_FORM";

    public static AiUiAction navigate(String path, String title, Map<String, Object> query, boolean auto) {
        return new AiUiAction(TYPE_NAVIGATE, path, title, null, query, null, auto);
    }

    public static AiUiAction openCreatePrefill(String path, String title, String form, Object payload, boolean auto) {
        return new AiUiAction(TYPE_OPEN_CREATE_PREFILL, path, title, form, null, payload, auto);
    }

    public static AiUiAction fillCurrentForm(String path, String title, String form, Object payload, boolean auto) {
        return new AiUiAction(TYPE_FILL_CURRENT_FORM, path, title, form, null, payload, auto);
    }
}
