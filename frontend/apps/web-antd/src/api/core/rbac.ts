import { requestClient } from '#/api/request';

export interface RbacUser {
  id: number;
  username: string;
  displayName: string;
  organizationId: number | null;
  organizationName: string | null;
  departmentId: number | null;
  departmentName: string | null;
  roleIds: number[];
}

export interface RbacRole {
  id: number;
  code: string;
  name: string;
  permissionCodes: string[];
}

export interface RbacPermission {
  code: string;
  name: string;
  resource: string;
}

export interface RbacOverview {
  users: RbacUser[];
  roles: RbacRole[];
  permissions: RbacPermission[];
}

export function getRbacOverviewApi() {
  return requestClient.get<RbacOverview>('/admin/rbac');
}

export function assignUserRolesApi(userId: number, roleIds: number[]) {
  return requestClient.put(`/admin/rbac/users/${userId}/roles`, { roleIds });
}

export function assignUserOrganizationRolesApi(
  userId: number,
  assignment: { organizationId: number | null; departmentId: number | null; roleIds: number[] },
) {
  return requestClient.put(`/admin/rbac/users/${userId}/assignment`, assignment);
}

export function assignRolePermissionsApi(roleId: number, permissionCodes: string[]) {
  return requestClient.put(`/admin/rbac/roles/${roleId}/permissions`, { permissionCodes });
}
