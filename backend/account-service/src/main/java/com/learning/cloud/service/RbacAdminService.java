package com.learning.cloud.service;

import com.learning.cloud.vo.RbacOverviewVo;
import com.learning.cloud.dto.UserOrganizationRoleAssignmentDto;
import com.learning.cloud.vo.UserOrganizationRoleAssignmentVo;
import java.util.List;
import java.util.Map;

public interface RbacAdminService {
  RbacOverviewVo overview();
  Map<String, Object> assignRoles(long userId, String operator, List<Long> roleIds);
  UserOrganizationRoleAssignmentVo assignOrganizationRoles(long userId, String operator, UserOrganizationRoleAssignmentDto request);
  Map<String, Object> assignPermissions(long roleId, List<String> permissionCodes);
}
