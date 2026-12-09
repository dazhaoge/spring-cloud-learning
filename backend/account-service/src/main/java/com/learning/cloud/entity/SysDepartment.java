package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 部门树节点；部门归属一个组织，可在同一组织内建立子部门。 */
@TableName("sys_department")
public class SysDepartment {
  @TableId(type = IdType.AUTO) private Long id;
  private Long organizationId;
  private Long parentId;
  private String code;
  private String name;
  private Integer sortOrder;
  private Boolean enabled;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public Long getOrganizationId() { return organizationId; }
  public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
  public Long getParentId() { return parentId; }
  public void setParentId(Long parentId) { this.parentId = parentId; }
  public String getCode() { return code; }
  public void setCode(String code) { this.code = code; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public Integer getSortOrder() { return sortOrder; }
  public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
  public Boolean getEnabled() { return enabled; }
  public void setEnabled(Boolean enabled) { this.enabled = enabled; }
}
