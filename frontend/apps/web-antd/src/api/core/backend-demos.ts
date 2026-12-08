import { requestClient } from '#/api/request';

export interface WalletAccount {
  accountNo: string;
  displayName: string;
  balance: number;
  version: number;
}

export interface WalletTransfer {
  transferId: number;
  status: 'SUCCEEDED' | 'REJECTED' | 'PROCESSING';
  fromAccount: string;
  toAccount: string;
  amount: number;
  duplicateRequest: boolean;
  message: string;
}

export interface WalletProjection {
  accountNo: string;
  balance: number | null;
  version: number | null;
  synchronizedView: boolean;
}

export interface CacheDemoForm {
  id: number;
  name: string;
  description: string;
  fromCache: boolean;
  found: boolean;
}

export interface JvmGcCollector {
  name: string;
  collectionCount: number;
  collectionTimeMs: number;
}

export interface JvmMetrics {
  javaVersion: string;
  vmName: string;
  availableProcessors: number;
  uptimeMs: number;
  heapUsedBytes: number;
  heapCommittedBytes: number;
  heapMaxBytes: number;
  heapUsagePercent: number | null;
  nonHeapUsedBytes: number;
  collectors: JvmGcCollector[];
}

export function getWalletAccountsApi() {
  return requestClient.get<WalletAccount[]>('/transactions/accounts');
}

export function transferWalletApi(idempotencyKey: string, data: {
  fromAccount: string;
  toAccount: string;
  amount: number;
}) {
  return requestClient.post<WalletTransfer>('/transactions/transfers', data, {
    headers: { 'Idempotency-Key': idempotencyKey },
  });
}

export function getWalletProjectionApi(accountNo: string) {
  return requestClient.get<WalletProjection>(`/transactions/accounts/${accountNo}/projection`);
}

export function getCacheDemoFormApi(id: number) {
  return requestClient.get<CacheDemoForm>(`/cache-demo/forms/${id}`);
}

export function searchFormsInEsApi(keyword: string, page = 1, size = 10) {
  return requestClient.get<Record<string, unknown>>('/search-demo', { params: { keyword, page, size } });
}

export function reindexFormsInEsApi() {
  return requestClient.post<Record<string, unknown>>('/search-demo/reindex');
}

export function getJvmMetricsApi() {
  return requestClient.get<JvmMetrics>('/jvm-demo/metrics');
}
