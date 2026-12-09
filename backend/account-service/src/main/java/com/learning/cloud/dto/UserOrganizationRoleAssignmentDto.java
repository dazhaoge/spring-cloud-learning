package com.learning.cloud.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** 用户的组织、部门和角色在一个请求中维护，避免界面保存出半套关系。 */
public record UserOrganizationRoleAssignmentDto(
    Long organizationId,
    Long departmentId,
    @NotNull List<Long> roleIds) {}
