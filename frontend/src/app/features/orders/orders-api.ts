import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { OrderCreate, OrderDetails, OrderUpdate } from '../../core/models/order.model';

/** me: my own orders. admin: someone else's. The API has one address for each. */
export type Scope = 'me' | 'admin';

export const ordersUrl = (scope: Scope): string => `/api/${scope}/orders`;

/** Changes to orders. Reading them is done by the pages, with apiResource. */
@Service()
export class OrdersApi {
  private readonly http = inject(HttpClient);

  create(order: OrderCreate): Promise<OrderDetails> {
    return this.post(ordersUrl('me'), order);
  }

  createFor(userId: number, order: OrderCreate): Promise<OrderDetails> {
    return this.post(ordersUrl('admin'), { ...order, userId });
  }

  update(scope: Scope, id: number, order: OrderUpdate): Promise<OrderDetails> {
    return firstValueFrom(this.http.put<OrderDetails>(`${ordersUrl(scope)}/${id}`, order));
  }

  cancel(scope: Scope, id: number, reason: string | null): Promise<OrderDetails> {
    return this.post(`${ordersUrl(scope)}/${id}/cancel`, { reason });
  }

  confirm(id: number): Promise<OrderDetails> {
    return this.post(`${ordersUrl('admin')}/${id}/confirm`, null);
  }

  deliver(id: number): Promise<OrderDetails> {
    return this.post(`${ordersUrl('admin')}/${id}/deliver`, null);
  }

  requestReturn(id: number, reason: string | null): Promise<unknown> {
    return this.post(`${ordersUrl('me')}/${id}/return-requests`, { reason });
  }

  private post(url: string, body: unknown): Promise<OrderDetails> {
    return firstValueFrom(this.http.post<OrderDetails>(url, body));
  }
}
