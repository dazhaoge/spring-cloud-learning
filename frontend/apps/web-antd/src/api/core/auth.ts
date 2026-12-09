import { baseRequestClient, requestClient } from '#/api/request';
import { useAccessStore } from '@vben/stores';

export namespace AuthApi {
  /** 登录接口参数 */
  export interface LoginParams {
    mode?: 'jwt' | 'oauth2';
    password?: string;
    username?: string;
  }

  /** 登录接口返回值 */
  export interface LoginResult {
    accessToken: string;
  }

  export interface RefreshTokenResult {
    data: string;
    status: number;
  }
}

/**
 * 登录
 */
export async function loginApi(data: AuthApi.LoginParams) {
  return requestClient.post<AuthApi.LoginResult>('/auth/login', data);
}

/** 模拟统一认证服务：用户同意后取得 code，再交换 access token。 */
export async function mockOAuthConsentApi() {
  return requestClient.post<{ code: string; state: string }>(
    '/auth/oauth2/mock-consent',
  );
}

export async function exchangeOAuthCodeApi(code: string) {
  return requestClient.post<AuthApi.LoginResult>('/auth/oauth2/token', { code });
}

/**
 * 刷新accessToken
 */
export async function refreshTokenApi() {
  return baseRequestClient.post<AuthApi.RefreshTokenResult>(
    '/auth/refresh',
    undefined,
    {
      withCredentials: true,
    },
  );
}

/** Use the base client to avoid re-entering the auth-expiry interceptor during logout. */
export async function logoutApi() {
  const token = useAccessStore().accessToken;
  return baseRequestClient.post('/auth/logout', undefined, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
}

/**
 * 获取用户权限码
 */
export async function getAccessCodesApi() {
  return requestClient.get<string[]>('/auth/codes');
}
