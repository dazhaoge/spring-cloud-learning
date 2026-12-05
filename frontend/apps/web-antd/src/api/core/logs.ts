import { requestClient } from '#/api/request';

export interface OperationLog {
  id: number;
  username: string;
  action: string;
  detail: string;
  result: string;
  createdAt: string;
}

export interface OperationLogPage {
  items: OperationLog[];
  total: number;
  page: number;
  size: number;
  totalPages: number;
}

export const getOperationLogsApi = (page: number, size: number, keyword = '') =>
  requestClient.get<OperationLogPage>('/logs', { params: { page, size, keyword } });
