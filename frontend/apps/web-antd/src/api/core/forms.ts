import { requestClient } from '#/api/request';

export interface DemoForm {
  id: number;
  name: string;
  description: string;
  createdAt: string;
}

export interface DemoFormPage {
  items: DemoForm[];
  total: number;
  page: number;
  size: number;
  totalPages: number;
}

export function getFormsApi(page: number, size: number, keyword = '', startDate?: string, endDate?: string) {
  return requestClient.get<DemoFormPage>('/forms', {
    params: { page, size, keyword, startDate, endDate },
  });
}

export function createFormApi(data: Pick<DemoForm, 'name' | 'description'>) {
  return requestClient.post<{ ok: boolean }>('/forms', data);
}

export function updateFormApi(id: number, data: Pick<DemoForm, 'name' | 'description'>) {
  return requestClient.put<{ updated: boolean }>(`/forms/${id}`, data);
}

export function deleteFormApi(id: number) {
  return requestClient.delete<{ deleted: boolean }>(`/forms/${id}`);
}
