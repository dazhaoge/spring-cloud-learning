import type { UserInfo } from '@vben/types';

import { requestClient } from '#/api/request';

export interface LearningUser {
  id: number;
  username: string;
  displayName: string;
  email: string;
  avatar: string;
  organizationId: number | null;
  organizationName: string | null;
  departmentId: number | null;
  departmentName: string | null;
}

export interface UserPage {
  items: LearningUser[];
  total: number;
  page: number;
  size: number;
  totalPages: number;
}

/**
 * 获取用户信息
 */
export async function getUserInfoApi() {
  return requestClient.get<UserInfo>('/user/info');
}

export async function getUsersApi(page = 1, size = 10) {
  return requestClient.get<UserPage>('/users', { params: { page, size } });
}

export async function getMyProfileApi() {
  return requestClient.get<LearningUser>('/users/me');
}

export async function updateMyProfileApi(data: Pick<LearningUser, 'displayName' | 'email'>) {
  return requestClient.put<LearningUser>('/users/me', data);
}

export async function uploadMyAvatarApi(file: File) {
  return requestClient.upload<{ url: string }>('/users/me/avatar', { file });
}
