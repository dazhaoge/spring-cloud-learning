import { requestClient } from '#/api/request';

export interface SeckillActivity {
  activityId: number;
  name: string;
  remainingStock: number;
  confirmedStock: number;
}

export interface SeckillResult {
  accepted: boolean;
  message: string;
  orderId: number | null;
  remainingStock: number | null;
  status: string;
}

export interface SeckillOrderStatus {
  orderId: number;
  activityId: number;
  status: 'PENDING' | 'SUCCEEDED' | 'FAILED' | string;
  createdAt: string;
}

export const getSeckillActivityApi = (activityId: number) =>
  requestClient.get<SeckillActivity>(`/seckill/${activityId}`);

export const createSeckillOrderApi = (activityId: number) =>
  requestClient.post<SeckillResult>(`/seckill/${activityId}/orders`, { activityId });

export const getSeckillOrderApi = (orderId: number) =>
  requestClient.get<SeckillOrderStatus>(`/seckill/orders/${orderId}`);
