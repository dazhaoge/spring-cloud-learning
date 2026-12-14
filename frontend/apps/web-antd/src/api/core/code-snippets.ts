import { requestClient } from '#/api/request';

export type SnippetLanguage = 'javascript' | 'typescript';

export interface CodeSnippet {
  id: number;
  title: string;
  description: string;
  language: SnippetLanguage;
  sourceCode: string;
  createdAt: string;
  updatedAt: string;
}

export interface CodeSnippetPage {
  items: CodeSnippet[];
  total: number;
  page: number;
  size: number;
  totalPages: number;
}

export interface CodeSnippetSave {
  title: string;
  description: string;
  language: SnippetLanguage;
  sourceCode: string;
}

export function getCodeSnippetsApi(page: number, size: number, keyword = '') {
  return requestClient.get<CodeSnippetPage>('/code-snippets', {
    params: { page, size, keyword },
  });
}

export function createCodeSnippetApi(payload: CodeSnippetSave) {
  return requestClient.post<CodeSnippet>('/code-snippets', payload);
}

export function updateCodeSnippetApi(id: number, payload: CodeSnippetSave) {
  return requestClient.put<CodeSnippet>(`/code-snippets/${id}`, payload);
}

export function deleteCodeSnippetApi(id: number) {
  return requestClient.delete<boolean>(`/code-snippets/${id}`);
}
