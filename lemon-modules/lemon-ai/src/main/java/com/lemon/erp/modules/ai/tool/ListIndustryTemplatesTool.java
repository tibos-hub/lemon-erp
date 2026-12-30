package com.lemon.erp.modules.ai.tool;

import com.lemon.erp.framework.ai.AiIndustryCatalogProvider;
import com.lemon.erp.framework.ai.AiSchema;
import com.lemon.erp.framework.ai.AiTool;
import com.lemon.erp.framework.ai.AiToolArgs;
import com.lemon.erp.framework.ai.AiToolResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 查询系统内置的行业模板与功能模块目录，用于根据新客户业务场景给出模块推荐
 */
@Component
@RequiredArgsConstructor
public class ListIndustryTemplatesTool implements AiTool {

    private final ObjectProvider<AiIndustryCatalogProvider> catalogProvider;

    @Override
    public String name() {
        return "list_industry_templates";
    }

    @Override
    public String labelKey() {
        return "ai.tool.industryTemplates";
    }

    @Override
    public String descriptionKey() {
        return "ai.tool.industryTemplates.desc";
    }

    @Override
    public Map<String, Object> parameters() {
        return AiSchema.object().build();
    }

    @Override
    public String permission() {
        return null;
    }

    @Override
    public Object execute(AiToolArgs args) {
        AiIndustryCatalogProvider provider = catalogProvider.getIfAvailable();
        if (provider == null) {
            return AiToolResult.of(new AiIndustryCatalogProvider.Catalog(List.of(), List.of()));
        }
        return AiToolResult.of(provider.currentCatalog());
    }
}
