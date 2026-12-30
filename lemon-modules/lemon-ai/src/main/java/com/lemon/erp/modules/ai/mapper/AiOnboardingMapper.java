package com.lemon.erp.modules.ai.mapper;

import org.apache.ibatis.annotations.Mapper;

/**
 * 新客户初始化进度只读检查 Mapper（所有查询表均带 tenant_id，由 MyBatis-Plus 租户插件自动隔离）
 */
@Mapper
public interface AiOnboardingMapper {

    CompanySnapshot selectCompany();

    long countDepts();

    long countUsers();

    long countWarehouses();

    long countMaterials();

    long countSuppliers();

    long countCustomers();

    long countBoms();

    long countAccounts();

    long countCashAccounts();

    long countStocks();

    long countPublishedWorkflows();

    record CompanySnapshot(String name, String taxNo, String taxpayerType, String accountingStandard) {
    }
}
