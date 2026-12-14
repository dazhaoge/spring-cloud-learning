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

/**
 * 获取用户信息
 */
export async function getUserInfoApi() {
  return requestClient.get<UserInfo>('/user/info');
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
