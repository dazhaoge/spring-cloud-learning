package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

/** 多对多关系表使用现有复合主键；查询和删除通过 LambdaWrapper 指定两列。 */
@TableName("sys_user_role")
public class SysUserRole {
  @TableField("user_id") private Long userId;
  @TableField("role_id") private Long roleId;

  public Long getUserId() { return userId; }
  public void setUserId(Long userId) { this.userId = userId; }
  public Long getRoleId() { return roleId; }
  public void setRoleId(Long roleId) { this.roleId = roleId; }
}
