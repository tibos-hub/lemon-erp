package com.lemon.erp.modules.ai.tool;

import com.lemon.erp.common.i18n.Messages;
import com.lemon.erp.framework.ai.AiSchema;
import com.lemon.erp.framework.ai.AiTool;
import com.lemon.erp.framework.ai.AiToolArgs;
import com.lemon.erp.framework.ai.AiToolResult;
import com.lemon.erp.modules.ai.mapper.AiOnboardingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 实时检查当前租户的基础资料初始化进度，配合实施指南为新客户输出分步引导清单
 */
@Component
@RequiredArgsConstructor
public class CheckInitProgressTool implements AiTool {

    private final AiOnboardingMapper mapper;

    @Override
    public String name() {
        return "check_init_progress";
    }

    @Override
    public String labelKey() {
        return "ai.tool.initProgress";
    }

    @Override
    public String descriptionKey() {
        return "ai.tool.initProgress.desc";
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
        AiOnboardingMapper.CompanySnapshot company = mapper.selectCompany();
        boolean companyReady = company != null && StringUtils.hasText(company.name()) && StringUtils.hasText(company.taxNo());
        long depts = mapper.countDepts();
        long users = mapper.countUsers();
        long warehouses = mapper.countWarehouses();
        long materials = mapper.countMaterials();
        long suppliers = mapper.countSuppliers();
        long customers = mapper.countCustomers();
        long boms = mapper.countBoms();
        long accounts = mapper.countAccounts();
        long cashAccounts = mapper.countCashAccounts();
        long stocks = mapper.countStocks();
        long workflows = mapper.countPublishedWorkflows();

        List<StepStatus> steps = new ArrayList<>();
        steps.add(step(1, "company", "ai.init.step.company", companyReady, companyReady ? 1 : 0, "/system/company", true));
        steps.add(step(2, "dept", "ai.init.step.dept", depts > 1, depts, "/system/dept", true));
        steps.add(step(3, "user", "ai.init.step.user", users > 1, users, "/system/user", true));
        steps.add(step(4, "warehouse", "ai.init.step.warehouse", warehouses > 0, warehouses, "/wms/warehouse", true));
        steps.add(step(5, "material", "ai.init.step.material", materials > 0, materials, "/wms/material", true));
        steps.add(step(6, "supplier", "ai.init.step.supplier", suppliers > 0, suppliers, "/scm/supplier", true));
        steps.add(step(7, "customer", "ai.init.step.customer", customers > 0, customers, "/scm/customer", true));
        steps.add(step(8, "cashAccount", "ai.init.step.cashAccount", cashAccounts > 0, cashAccounts, "/fin/cash-account", true));
        steps.add(step(9, "openingStock", "ai.init.step.openingStock", stocks > 0, stocks, "/wms/in", false));
        steps.add(step(10, "bom", "ai.init.step.bom", boms > 0, boms, "/mes/bom", false));
        steps.add(step(11, "workflow", "ai.init.step.workflow", workflows > 0, workflows, "/workflow/model", false));

        long requiredDone = steps.stream().filter(s -> s.required() && s.ready()).count();
        long requiredTotal = steps.stream().filter(StepStatus::required).count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requiredCompleted", requiredDone);
        out.put("requiredTotal", requiredTotal);
        out.put("accountingAccountsCount", accounts);
        if (company != null) {
            out.put("companyName", company.name());
            out.put("taxpayerType", company.taxpayerType());
            out.put("accountingStandard", company.accountingStandard());
        }
        out.put("steps", steps);
        return AiToolResult.of(out);
    }

    private static StepStatus step(int order, String key, String nameKey, boolean ready, long count, String route, boolean required) {
        return new StepStatus(order, key, Messages.get(nameKey), ready, count, route, required);
    }

    public record StepStatus(int order, String key, String name, boolean ready, long count, String route, boolean required) {
    }
}
