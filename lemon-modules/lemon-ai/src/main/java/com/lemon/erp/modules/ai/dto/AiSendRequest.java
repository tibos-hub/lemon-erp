package com.lemon.erp.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 发送一条提问（可选附带当前前端页面上下文，供数字机器人感知当前页面与活跃表单）
 */
public record AiSendRequest(
        @NotBlank(message = "{ai.valid.contentRequired}")
        @Size(max = 4000, message = "{ai.valid.contentTooLong}")
        String content,
        AiPageContext context
) {

    public AiSendRequest(String content) {
        this(content, null);
    }
}
