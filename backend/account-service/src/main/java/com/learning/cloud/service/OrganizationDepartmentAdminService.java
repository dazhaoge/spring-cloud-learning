package com.learning.cloud.service;

import com.learning.cloud.dto.DepartmentRequestDto;
import com.learning.cloud.dto.OrganizationRequestDto;
import com.learning.cloud.vo.OrganizationTreeNodeVo;
import java.util.List;

public interface OrganizationDepartmentAdminService {
  List<OrganizationTreeNodeVo> tree();
  OrganizationTreeNodeVo createOrganization(OrganizationRequestDto request);
  OrganizationTreeNodeVo updateOrganization(long id, OrganizationRequestDto request);
  void deleteOrganization(long id);
  OrganizationTreeNodeVo createDepartment(DepartmentRequestDto request);
  OrganizationTreeNodeVo updateDepartment(long id, DepartmentRequestDto request);
  void deleteDepartment(long id);
}
