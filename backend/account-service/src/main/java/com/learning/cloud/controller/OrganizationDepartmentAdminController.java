package com.learning.cloud.controller;

import com.learning.cloud.dto.DepartmentRequestDto;
import com.learning.cloud.dto.OrganizationRequestDto;
import com.learning.cloud.service.OrganizationDepartmentAdminService;
import com.learning.cloud.vo.OrganizationTreeNodeVo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 组织部门管理接口复用 RBAC 管理权限，Controller 只负责 HTTP 编排。 */
@RestController
@RequestMapping("/api/admin/rbac")
@PreAuthorize("hasAuthority('rbac:manage')")
public class OrganizationDepartmentAdminController {
  private final OrganizationDepartmentAdminService service;

  public OrganizationDepartmentAdminController(OrganizationDepartmentAdminService service) {
    this.service = service;
  }

  @GetMapping("/organization-tree")
  public List<OrganizationTreeNodeVo> tree() { return service.tree(); }

  @PostMapping("/organizations")
  public OrganizationTreeNodeVo createOrganization(@Valid @RequestBody OrganizationRequestDto request) {
    return service.createOrganization(request);
  }

  @PutMapping("/organizations/{id}")
  public OrganizationTreeNodeVo updateOrganization(@PathVariable long id,
      @Valid @RequestBody OrganizationRequestDto request) {
    return service.updateOrganization(id, request);
  }

  @DeleteMapping("/organizations/{id}")
  public void deleteOrganization(@PathVariable long id) { service.deleteOrganization(id); }

  @PostMapping("/departments")
  public OrganizationTreeNodeVo createDepartment(@Valid @RequestBody DepartmentRequestDto request) {
    return service.createDepartment(request);
  }

  @PutMapping("/departments/{id}")
  public OrganizationTreeNodeVo updateDepartment(@PathVariable long id,
      @Valid @RequestBody DepartmentRequestDto request) {
    return service.updateDepartment(id, request);
  }

  @DeleteMapping("/departments/{id}")
  public void deleteDepartment(@PathVariable long id) { service.deleteDepartment(id); }
}
