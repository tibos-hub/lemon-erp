package com.lemon.erp.framework.ai;

import java.util.List;

/**
 * 系统预置行业模板与功能模块目录（SPI，由 system 模块实现，ai 模块消费），用于新客户初次使用时的场景推荐。
 */
public interface AiIndustryCatalogProvider {

    Catalog currentCatalog();

    record FeatureItem(String key, String name, String group, String description, boolean required, List<String> requires) {
    }

    record IndustryItem(String key, String name, String description, List<String> features) {
    }

    record Catalog(List<FeatureItem> features, List<IndustryItem> industries) {
    }
}
