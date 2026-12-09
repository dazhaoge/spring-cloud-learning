import { requestClient } from '#/api/request';

export interface StoreProduct {
  id: number;
  sku: string;
  name: string;
  description: string;
  price: number;
  priceVersion: number;
  status: 'DRAFT' | 'ACTIVE' | 'OFF_SHELF';
}

export interface CartLine {
  productId: number;
  quantity: number;
  lineToken: string;
}

export interface OrderLine {
  productId: number;
  sku: string;
  name: string;
  price: number;
  quantity: number;
  lineAmount: number;
}

export interface CommerceOrder {
  orderNo: string;
  status: 'PENDING_INVENTORY' | 'PENDING_PAYMENT' | 'PAYMENT_PROCESSING' | 'PAID' | 'CANCELLED' | 'REJECTED';
  totalAmount: number;
  paymentDeadline: string | null;
  createdAt: string;
  items: OrderLine[];
}

export interface DemoWallet {
  accountNo: string;
  ownerName: string;
  balance: number;
  version: number;
}

export interface PaymentLedgerEntry {
  paymentNo: string;
  accountNo: string;
  entryType: string;
  amount: number;
  createdAt: string;
}

export interface CommercePayment {
  paymentNo: string;
  orderNo: string;
  amount: number;
  status: 'SUCCEEDED' | 'REJECTED' | 'PROCESSING';
  message: string;
  duplicateRequest: boolean;
}

export const getStoreProductsApi = () => requestClient.get<StoreProduct[]>('/store/products');
export const getManageableProductsApi = () => requestClient.get<StoreProduct[]>('/store/products/manage');
export const getStoreInventoryApi = () => requestClient.get<{ productId: number; total: number; available: number; reserved: number; sold: number; version: number }[]>('/store/inventory');
export const publishProductApi = (productId: number) => requestClient.request<StoreProduct>(`/store/products/${productId}/publish`, { method: 'PATCH' });
export const unpublishProductApi = (productId: number) => requestClient.request<StoreProduct>(`/store/products/${productId}/unpublish`, { method: 'PATCH' });

export const getCartApi = () => requestClient.get<CartLine[]>('/store/cart');
export const addCartItemApi = (productId: number, quantity: number) => requestClient.post<CartLine[]>('/store/cart/items', { productId, quantity });
export const updateCartQuantityApi = (productId: number, quantity: number) => requestClient.put<CartLine[]>(`/store/cart/items/${productId}`, { quantity });
export const removeCartItemApi = (productId: number) => requestClient.delete<CartLine[]>(`/store/cart/items/${productId}`);

export const getCommerceOrdersApi = () => requestClient.get<CommerceOrder[]>('/store/orders');
export const confirmCartApi = (idempotencyKey: string) => requestClient.post<CommerceOrder>('/store/orders', {}, { headers: { 'Idempotency-Key': idempotencyKey } });
export const cancelCommerceOrderApi = (orderNo: string) => requestClient.delete<unknown>(`/store/orders/${orderNo}`);
export const payCommerceOrderApi = (orderNo: string, idempotencyKey: string) => requestClient.post<CommercePayment>(`/store/payments/orders/${orderNo}`, {}, { headers: { 'Idempotency-Key': idempotencyKey } });
export const getCommerceWalletApi = () => requestClient.get<DemoWallet>('/store/payments/wallet');
export const getCommerceLedgerApi = () => requestClient.get<PaymentLedgerEntry[]>('/store/payments/wallet/ledger');
