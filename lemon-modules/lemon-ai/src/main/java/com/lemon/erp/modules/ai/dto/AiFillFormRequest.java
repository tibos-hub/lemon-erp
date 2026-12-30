package com.lemon.erp.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 当前页面自然语言快捷填表请求
 */
public record AiFillFormRequest(
        @NotBlank(message = "{ai.valid.contentRequired}")
        @Size(max = 4000, message = "{ai.valid.contentTooLong}")
        String instruction,
        @NotNull(message = "{ai.valid.formContextRequired}")
        AiPageContext.FormContext form
) {
}
