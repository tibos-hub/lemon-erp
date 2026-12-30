package com.lemon.erp.modules.ai.service;

import com.lemon.erp.modules.ai.dto.AiPageContext;

/**
 * 当前对话轮次的页面上下文（ThreadLocal，由 {@link AiChatStreamService} 在执行流式对话线程中绑定并在结束后清理）
 */
public final class AiChatContext {

    private static final ThreadLocal<AiPageContext> CURRENT = new ThreadLocal<>();

    private AiChatContext() {
    }

    public static void set(AiPageContext context) {
        if (context == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(context);
        }
    }

    public static AiPageContext get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
