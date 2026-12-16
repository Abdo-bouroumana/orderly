import { OrderStatus, OrderType } from '../../core/models/order.model';
import { statusLabel } from '../../shared/ui/status-badge';

export const typeLabel = (type: OrderType): string => (type === 'PRODUCT' ? 'Product' : 'Service');

export const ORDER_TYPES = (['PRODUCT', 'SERVICE'] as const).map((value) => ({
  value,
  label: typeLabel(value),
}));

const statuses: OrderStatus[] = ['PENDING', 'CONFIRMED', 'DELIVERED', 'CANCELLED'];
export const ORDER_STATUSES = statuses.map((value) => ({ value, label: statusLabel(value) }));
