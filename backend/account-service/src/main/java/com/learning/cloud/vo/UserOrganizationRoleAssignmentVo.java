package com.learning.cloud.vo;

import java.util.List;

/** 保存人员组织、部门和角色后的明确响应，未分配的关系保持 JSON null。 */
public record UserOrganizationRoleAssignmentVo(Long userId, Long organizationId, Long departmentId,
    List<Long> roleIds) {}
