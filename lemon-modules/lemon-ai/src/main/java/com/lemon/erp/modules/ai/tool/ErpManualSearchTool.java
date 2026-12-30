package com.lemon.erp.modules.ai.tool;

import com.lemon.erp.framework.ai.AiSchema;
import com.lemon.erp.framework.ai.AiTool;
import com.lemon.erp.framework.ai.AiToolArgs;
import com.lemon.erp.framework.ai.AiToolResult;
import com.lemon.erp.modules.ai.service.AiKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 检索内置 Markdown 业务手册，帮助数字机器人准确回答功能用法、业务规则、单据流程与初始化步骤
 */
@Component
@RequiredArgsConstructor
public class ErpManualSearchTool implements AiTool {

    private final AiKnowledgeService knowledgeService;

    @Override
    public String name() {
        return "erp_manual_search";
    }

    @Override
    public String labelKey() {
        return "ai.tool.manualSearch";
    }

    @Override
    public String descriptionKey() {
        return "ai.tool.manualSearch.desc";
    }

    @Override
    public Map<String, Object> parameters() {
        return AiSchema.object()
                .prop("query", AiSchema.string("ai.tool.param.query").maxLength(200), true)
                .prop("limit", AiSchema.integer("ai.tool.param.limit").min(1).max(6), false)
                .build();
    }

    @Override
    public String permission() {
        return null;
    }

    @Override
    public Object execute(AiToolArgs args) {
        String query = args.getString("query");
        int limit = args.getInt("limit", 4);
        List<AiKnowledgeService.SearchHit> hits = knowledgeService.search(query, limit);
        return AiToolResult.rows(hits, (long) hits.size());
    }
}
