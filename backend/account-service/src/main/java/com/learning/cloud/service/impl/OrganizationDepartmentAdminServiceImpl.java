package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.dto.DepartmentRequestDto;
import com.learning.cloud.dto.OrganizationRequestDto;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.entity.SysDepartment;
import com.learning.cloud.entity.SysOrganization;
import com.learning.cloud.mapper.DemoUserMapper;
import com.learning.cloud.mapper.SysDepartmentMapper;
import com.learning.cloud.mapper.SysOrganizationMapper;
import com.learning.cloud.service.OrganizationDepartmentAdminService;
import com.learning.cloud.vo.OrganizationTreeNodeVo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 维护组织、部门两级树，并保护仍被子节点或人员引用的数据。 */
@Service
public class OrganizationDepartmentAdminServiceImpl implements OrganizationDepartmentAdminService {
  private final SysOrganizationMapper organizations;
  private final SysDepartmentMapper departments;
  private final DemoUserMapper users;

  public OrganizationDepartmentAdminServiceImpl(SysOrganizationMapper organizations,
      SysDepartmentMapper departments, DemoUserMapper users) {
    this.organizations = organizations;
    this.departments = departments;
    this.users = users;
  }

  @Override
  public List<OrganizationTreeNodeVo> tree() {
    List<SysOrganization> organizationRows = organizations.selectList(
        Wrappers.<SysOrganization>lambdaQuery().orderByAsc(SysOrganization::getSortOrder).orderByAsc(SysOrganization::getId));
    List<SysDepartment> departmentRows = departments.selectList(
        Wrappers.<SysDepartment>lambdaQuery().orderByAsc(SysDepartment::getSortOrder).orderByAsc(SysDepartment::getId));
    Map<Long, List<SysOrganization>> childOrganizations = organizationRows.stream()
        .collect(Collectors.groupingBy(row -> parentKey(row.getParentId())));
    Map<Long, List<SysDepartment>> departmentsByOrganization = departmentRows.stream()
        .collect(Collectors.groupingBy(SysDepartment::getOrganizationId));
    Map<String, List<SysDepartment>> childDepartments = departmentRows.stream()
        .collect(Collectors.groupingBy(row -> departmentKey(row.getOrganizationId(), row.getParentId())));

    // Root organizations are the only top-level nodes; departments always live under their organization.
    return childOrganizations.getOrDefault(0L, List.of()).stream()
        .map(row -> organizationNode(row, childOrganizations, departmentsByOrganization, childDepartments)).toList();
  }

  private OrganizationTreeNodeVo organizationNode(SysOrganization organization,
      Map<Long, List<SysOrganization>> childOrganizations,
      Map<Long, List<SysDepartment>> departmentsByOrganization,
      Map<String, List<SysDepartment>> childDepartments) {
    List<OrganizationTreeNodeVo> children = new ArrayList<>();
    children.addAll(childOrganizations.getOrDefault(organization.getId(), List.of()).stream()
        .map(row -> organizationNode(row, childOrganizations, departmentsByOrganization, childDepartments)).toList());
    children.addAll(departmentsByOrganization.getOrDefault(organization.getId(), List.of()).stream()
        .filter(row -> parentKey(row.getParentId()) == 0L)
        .map(row -> departmentNode(row, childDepartments)).toList());
    return organizationNode(organization, children);
  }

  private OrganizationTreeNodeVo organizationNode(SysOrganization row, List<OrganizationTreeNodeVo> children) {
    return new OrganizationTreeNodeVo("organization-" + row.getId(), row.getName(), "organization",
        row.getId(), row.getId(), row.getParentId(), row.getCode(), row.getEnabled(), children);
  }

  private OrganizationTreeNodeVo departmentNode(SysDepartment row, Map<String, List<SysDepartment>> childDepartments) {
    List<OrganizationTreeNodeVo> children = childDepartments
        .getOrDefault(departmentKey(row.getOrganizationId(), row.getId()), List.of()).stream()
        .map(child -> departmentNode(child, childDepartments)).toList();
    return new OrganizationTreeNodeVo("department-" + row.getId(), row.getName(), "department",
        row.getId(), row.getOrganizationId(), row.getParentId(), row.getCode(), row.getEnabled(), children);
  }

  @Override
  @Transactional
  public OrganizationTreeNodeVo createOrganization(OrganizationRequestDto request) {
    validateOrganization(request, null);
    SysOrganization row = new SysOrganization();
    apply(row, request);
    organizations.insert(row);
    return organizationNode(row, List.of());
  }

  @Override
  @Transactional
  public OrganizationTreeNodeVo updateOrganization(long id, OrganizationRequestDto request) {
    SysOrganization row = requireOrganization(id);
    validateOrganization(request, id);
    if (request.parentId() != null && organizationDescendants(id).contains(request.parentId())) {
      throw badRequest("不能将组织移动到自己的下级组织中");
    }
    apply(row, request);
    organizations.updateById(row);
    return organizationNode(row, List.of());
  }

  @Override
  @Transactional
  public void deleteOrganization(long id) {
    requireOrganization(id);
    if (organizations.selectCount(Wrappers.<SysOrganization>lambdaQuery().eq(SysOrganization::getParentId, id)) > 0
        || departments.selectCount(Wrappers.<SysDepartment>lambdaQuery().eq(SysDepartment::getOrganizationId, id)) > 0
        || users.selectCount(Wrappers.<DemoUser>lambdaQuery().eq(DemoUser::getOrganizationId, id)) > 0) {
      throw badRequest("组织下仍有子组织、部门或人员，无法删除");
    }
    organizations.deleteById(id);
  }

  @Override
  @Transactional
  public OrganizationTreeNodeVo createDepartment(DepartmentRequestDto request) {
    validateDepartment(request, null);
    SysDepartment row = new SysDepartment();
    apply(row, request);
    departments.insert(row);
    return departmentNode(row, Map.of());
  }

  @Override
  @Transactional
  public OrganizationTreeNodeVo updateDepartment(long id, DepartmentRequestDto request) {
    SysDepartment row = requireDepartment(id);
    validateDepartment(request, id);
    if (!row.getOrganizationId().equals(request.organizationId())
        && (departments.selectCount(Wrappers.<SysDepartment>lambdaQuery().eq(SysDepartment::getParentId, id)) > 0
            || users.selectCount(Wrappers.<DemoUser>lambdaQuery().eq(DemoUser::getDepartmentId, id)) > 0)) {
      throw badRequest("部门已有下级部门或绑定人员时，不能直接移动到其他组织");
    }
    if (request.parentId() != null && departmentDescendants(request.organizationId(), id).contains(request.parentId())) {
      throw badRequest("不能将部门移动到自己的下级部门中");
    }
    apply(row, request);
    departments.updateById(row);
    return departmentNode(row, Map.of());
  }

  @Override
  @Transactional
  public void deleteDepartment(long id) {
    requireDepartment(id);
    if (departments.selectCount(Wrappers.<SysDepartment>lambdaQuery().eq(SysDepartment::getParentId, id)) > 0
        || users.selectCount(Wrappers.<DemoUser>lambdaQuery().eq(DemoUser::getDepartmentId, id)) > 0) {
      throw badRequest("部门下仍有子部门或人员，无法删除");
    }
    departments.deleteById(id);
  }

  private void validateOrganization(OrganizationRequestDto request, Long currentId) {
    if (request.parentId() != null) {
      SysOrganization parent = requireOrganization(request.parentId());
      if (!Boolean.TRUE.equals(parent.getEnabled())) throw badRequest("不能将组织挂到已停用的上级组织下");
      if (request.parentId().equals(currentId)) throw badRequest("组织不能将自己设为上级");
    }
    Long duplicate = organizations.selectCount(Wrappers.<SysOrganization>lambdaQuery()
        .eq(SysOrganization::getCode, request.code().trim())
        .ne(currentId != null, SysOrganization::getId, currentId));
    if (duplicate > 0) throw badRequest("组织编码已存在");
  }

  private void validateDepartment(DepartmentRequestDto request, Long currentId) {
    SysOrganization organization = requireOrganization(request.organizationId());
    if (!Boolean.TRUE.equals(organization.getEnabled())) throw badRequest("不能在已停用的组织下维护部门");
    if (request.parentId() != null) {
      SysDepartment parent = requireDepartment(request.parentId());
      if (!Boolean.TRUE.equals(parent.getEnabled())) throw badRequest("不能将部门挂到已停用的上级部门下");
      if (!request.organizationId().equals(parent.getOrganizationId())) throw badRequest("上级部门必须属于同一组织");
      if (request.parentId().equals(currentId)) throw badRequest("部门不能将自己设为上级");
    }
    Long duplicate = departments.selectCount(Wrappers.<SysDepartment>lambdaQuery()
        .eq(SysDepartment::getOrganizationId, request.organizationId())
        .eq(SysDepartment::getCode, request.code().trim())
        .ne(currentId != null, SysDepartment::getId, currentId));
    if (duplicate > 0) throw badRequest("同一组织中的部门编码不能重复");
  }

  private Set<Long> organizationDescendants(long id) {
    List<SysOrganization> all = organizations.selectList(null);
    Map<Long, List<SysOrganization>> children = all.stream()
        .collect(Collectors.groupingBy(row -> parentKey(row.getParentId())));
    Set<Long> descendants = new java.util.HashSet<>();
    collectOrganizationIds(id, children, descendants);
    return descendants;
  }

  private void collectOrganizationIds(long id, Map<Long, List<SysOrganization>> children, Set<Long> descendants) {
    for (SysOrganization child : children.getOrDefault(id, List.of())) {
      if (descendants.add(child.getId())) collectOrganizationIds(child.getId(), children, descendants);
    }
  }

  private Set<Long> departmentDescendants(long organizationId, long id) {
    Map<Long, List<SysDepartment>> children = departments.selectList(
            Wrappers.<SysDepartment>lambdaQuery().eq(SysDepartment::getOrganizationId, organizationId))
        .stream().collect(Collectors.groupingBy(row -> parentKey(row.getParentId())));
    Set<Long> descendants = new java.util.HashSet<>();
    collectDepartmentIds(id, children, descendants);
    return descendants;
  }

  private void collectDepartmentIds(long id, Map<Long, List<SysDepartment>> children, Set<Long> descendants) {
    for (SysDepartment child : children.getOrDefault(id, List.of())) {
      if (descendants.add(child.getId())) collectDepartmentIds(child.getId(), children, descendants);
    }
  }

  private SysOrganization requireOrganization(long id) {
    SysOrganization row = organizations.selectById(id);
    if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "组织不存在");
    return row;
  }

  private SysDepartment requireDepartment(long id) {
    SysDepartment row = departments.selectById(id);
    if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "部门不存在");
    return row;
  }

  private void apply(SysOrganization row, OrganizationRequestDto request) {
    row.setCode(request.code().trim());
    row.setName(request.name().trim());
    row.setParentId(request.parentId());
    row.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
    row.setEnabled(request.enabled() == null || request.enabled());
  }

  private void apply(SysDepartment row, DepartmentRequestDto request) {
    row.setOrganizationId(request.organizationId());
    row.setParentId(request.parentId());
    row.setCode(request.code().trim());
    row.setName(request.name().trim());
    row.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
    row.setEnabled(request.enabled() == null || request.enabled());
  }

  private ResponseStatusException badRequest(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }

  private static Long parentKey(Long id) { return id == null ? 0L : id; }
  private static String departmentKey(Long organizationId, Long parentId) {
    return organizationId + ":" + parentKey(parentId);
  }
}
