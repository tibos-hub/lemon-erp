package com.lemon.erp.modules.system.ai;

import com.lemon.erp.framework.ai.AiIndustryCatalogProvider;
import com.lemon.erp.modules.system.dto.FeatureCatalogView;
import com.lemon.erp.modules.system.service.SysFeatureService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 将 {@link SysFeatureService#catalog()} 暴露给 AI 数字机器人用于行业模板推荐
 */
@Component
@RequiredArgsConstructor
public class SysAiIndustryCatalogProvider implements AiIndustryCatalogProvider {

    private final SysFeatureService featureService;

    @Override
    public Catalog currentCatalog() {
        FeatureCatalogView view = featureService.catalog();
        return new Catalog(
                view.features().stream()
                        .map(f -> new FeatureItem(f.key(), f.name(), f.group(), f.description(), f.required(), f.requires()))
                        .toList(),
                view.industries().stream()
                        .map(i -> new IndustryItem(i.key(), i.name(), i.description(), i.features()))
                        .toList()
        );
    }
}
