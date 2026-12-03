package com.learning.cloud.service;

import com.learning.cloud.vo.RbacOverviewVo;
import java.util.List;
import java.util.Map;

public interface RbacAdminService {
  RbacOverviewVo overview();
  Map<String, Object> assignRoles(long userId, String operator, List<Long> roleIds);
  Map<String, Object> assignPermissions(long roleId, List<String> permissionCodes);
}
