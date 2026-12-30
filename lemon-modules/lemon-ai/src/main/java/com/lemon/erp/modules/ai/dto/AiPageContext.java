package com.lemon.erp.modules.ai.dto;

import java.util.List;
import java.util.Map;

/**
 * 前端发送对话时附带的当前页面上下文，让数字机器人感知用户当前所在页面与活跃表单
 *
 * @param route 当前前端路由路径，如 {@code /wms/warehouse}
 * @param title 当前页面标题
 * @param form  当前页面注册的可填表单元数据（无注册表单时为 null）
 */
public record AiPageContext(String route, String title, FormContext form) {

    /**
     * 当前页面的表单描述（由前端 useCopilotForm 注册）
     *
     * @param key    表单唯一标识
     * @param title  表单名称
     * @param open   表单抽屉/弹窗当前是否已打开
     * @param fields 可填写字段清单
     * @param values 表单当前已有值（可选，仅作辅助理解）
     */
    public record FormContext(String key, String title, boolean open, List<FieldSpec> fields, Map<String, Object> values) {
    }

    /**
     * 单个表单字段说明
     */
    public record FieldSpec(String name, String label, String type, boolean required, String description, List<OptionSpec> options) {
    }

    /**
     * 枚举 / 下拉选项
     */
    public record OptionSpec(String value, String label) {
    }
}
