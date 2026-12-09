package com.learning.cloud.vo;

import java.util.List;

/** 前端组织/部门树节点；key 全局唯一并显式携带类型。 */
public record OrganizationTreeNodeVo(
    String key,
    String title,
    String type,
    Long id,
    Long organizationId,
    Long parentId,
    String code,
    Boolean enabled,
    List<OrganizationTreeNodeVo> children) {}
