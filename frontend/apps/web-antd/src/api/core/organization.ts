import { requestClient } from '#/api/request';

export interface OrganizationTreeNode {
  key: string;
  title: string;
  type: 'organization' | 'department';
  id: number;
  organizationId: number;
  parentId: number | null;
  code: string;
  enabled: boolean;
  children: OrganizationTreeNode[];
}

export interface OrganizationRequest {
  code: string;
  name: string;
  parentId: number | null;
  sortOrder: number;
  enabled: boolean;
}

export interface DepartmentRequest extends OrganizationRequest {
  organizationId: number;
}

export function getOrganizationTreeApi() {
  return requestClient.get<OrganizationTreeNode[]>('/admin/rbac/organization-tree');
}

export function createOrganizationApi(request: OrganizationRequest) {
  return requestClient.post<OrganizationTreeNode>('/admin/rbac/organizations', request);
}

export function updateOrganizationApi(id: number, request: OrganizationRequest) {
  return requestClient.put<OrganizationTreeNode>(`/admin/rbac/organizations/${id}`, request);
}

export function deleteOrganizationApi(id: number) {
  return requestClient.delete(`/admin/rbac/organizations/${id}`);
}

export function createDepartmentApi(request: DepartmentRequest) {
  return requestClient.post<OrganizationTreeNode>('/admin/rbac/departments', request);
}

export function updateDepartmentApi(id: number, request: DepartmentRequest) {
  return requestClient.put<OrganizationTreeNode>(`/admin/rbac/departments/${id}`, request);
}

export function deleteDepartmentApi(id: number) {
  return requestClient.delete(`/admin/rbac/departments/${id}`);
}
