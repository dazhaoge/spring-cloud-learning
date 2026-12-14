import { requestClient } from '#/api/request';

export interface NotificationRecord {
  id: number;
  eventId: string;
  title: string;
  message: string;
  link?: string;
  isRead: boolean;
  createdAt: string;
}

export interface NotificationPage {
  items: NotificationRecord[];
  total: number;
  page: number;
  size: number;
  totalPages: number;
}

export function getNotificationsApi(page = 1, size = 50) {
  return requestClient.get<NotificationPage>('/notifications', { params: { page, size } });
}

export function createNotificationWebSocketTicketApi() {
  return requestClient.post<{ ticket: string; expiresInSeconds: number }>(
    '/notifications/ws-ticket',
  );
}

export function markNotificationReadApi(id: number | string) {
  return requestClient.put<boolean>(`/notifications/${id}/read`);
}

export function markAllNotificationsReadApi() {
  return requestClient.post<boolean>('/notifications/read-all');
}

export function deleteNotificationApi(id: number | string) {
  return requestClient.delete<boolean>(`/notifications/${id}`);
}

export function clearNotificationsApi() {
  return requestClient.delete<boolean>('/notifications');
}
