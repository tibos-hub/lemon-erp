package com.lemon.erp.modules.ai.dto;

import java.util.List;
import java.util.Map;

/**
 * 通用自然语言填表结果
 *
 * @param form             表单标识
 * @param fields           解析出的字段键值对（已按表单定义过滤白名单并转换类型）
 * @param notes            需要用户核对或补充的提示说明
 * @param promptTokens     输入 token
 * @param completionTokens 输出 token
 */
public record AiFillFormResult(
        String form,
        Map<String, Object> fields,
        List<String> notes,
        int promptTokens,
        int completionTokens
) {
}
