import { requestClient } from '#/api/request';

export interface KnowledgeConnection {
  configured: boolean;
  apiKeyConfigured: boolean;
  imageCaptionConfigured: boolean;
  weiboSyncConfigured: boolean;
  datasetCount: number;
  baseUrl: string;
  provider: string;
  secretStoredOnServer: boolean;
}

export interface KnowledgeDataset {
  id: string;
  name: string;
}

export interface KnowledgeSource {
  id: string;
  datasetId: string;
  sourceType: 'FILE' | 'WEB' | 'WEIBO' | 'WEIBO_IMAGE';
  title: string;
  url: string | null;
  publishedAt: string | null;
  importedAt: string;
  expiresAt: string | null;
  status: string;
}

export interface KnowledgeSourcePage {
  items: KnowledgeSource[];
  total: number;
  page: number;
  size: number;
  totalPages: number;
}

export interface KnowledgeJob {
  id: string;
  sourceType: 'FILE' | 'WEB' | 'WEIBO';
  sourceName: string;
  status: 'QUEUED' | 'PROCESSING' | 'INDEXING' | 'SUCCEEDED' | 'FAILED' | 'DUPLICATE';
  createdAt: string;
  updatedAt: string;
  errorMessage: string;
}

export interface WeiboSyncJob {
  id: string;
  status: 'QUEUED' | 'PROCESSING' | 'SUCCEEDED' | 'FAILED';
  sinceAt: string;
  untilAt: string;
  currentPage: number;
  acceptedCount: number;
  duplicateCount: number;
  errorMessage: string;
  updatedAt: string;
}

export function getKnowledgeConnectionApi() {
  return requestClient.get<KnowledgeConnection>('/knowledge/connection');
}

export function getKnowledgeDatasetsApi(page = 1, limit = 20) {
  return requestClient.get<KnowledgeDataset[]>('/knowledge/datasets', {
    params: { page, limit },
  });
}

export function uploadKnowledgeFileApi(datasetId: string, file: File) {
  return requestClient.upload<{ jobId: string; status: string }>('/knowledge/documents/upload', {
    datasetId,
    file,
  });
}

export function importKnowledgeWebsiteApi(datasetId: string, url: string) {
  return requestClient.post<{ jobId: string; status: string }>('/knowledge/documents/web', { datasetId, url });
}

export function importWeiboPostApi(payload: {
  datasetId: string;
  postId: string;
  text: string;
  url?: string;
  publishedAt: string;
}) {
  return requestClient.post<{ jobId: string; status: string }>('/knowledge/documents/weibo', payload);
}

export function syncWeiboApi() {
  return requestClient.post<WeiboSyncJob>('/knowledge/weibo/sync');
}

export function retryWeiboSyncApi(jobId: string) {
  return requestClient.post<WeiboSyncJob>(`/knowledge/weibo/sync/${jobId}/retry`);
}

export function getWeiboSyncJobApi(jobId: string) {
  return requestClient.get<WeiboSyncJob>(`/knowledge/weibo/sync/${jobId}`);
}

export function getLatestWeiboSyncJobApi() {
  return requestClient.get<WeiboSyncJob>('/knowledge/weibo/sync/latest');
}

export function getKnowledgeJobsApi(limit = 30) {
  return requestClient.get<KnowledgeJob[]>('/knowledge/jobs', { params: { limit } });
}

export function getKnowledgeSourcesApi(datasetId: string, page = 1, size = 10) {
  return requestClient.get<KnowledgeSourcePage>('/knowledge/sources', {
    params: { datasetId, page, size },
  });
}
