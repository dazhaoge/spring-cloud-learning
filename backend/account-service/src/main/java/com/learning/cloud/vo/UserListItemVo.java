package com.learning.cloud.vo;

import com.learning.cloud.entity.DemoUser;

public record UserListItemVo(Long id, String username, String displayName, String email, String avatar,
    Long organizationId, String organizationName, Long departmentId, String departmentName) {
  public static UserListItemVo from(DemoUser user, String organizationName, String departmentName) {
    return new UserListItemVo(user.getId(), user.getUsername(), user.getDisplayName(), user.getEmail(), user.getAvatar(),
        user.getOrganizationId(), organizationName, user.getDepartmentId(), departmentName);
  }
}
