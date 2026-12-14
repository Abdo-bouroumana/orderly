package net.bouroumana.ordermanagement.order;

/** Query-string filters of the order lists. Every field is optional. */
public final class OrderFilters {

    private OrderFilters() {
    }

    /** GET /api/me/orders?title=&type=&status= */
    public record Mine(String title, OrderType type, OrderStatus status) {
    }

    /** GET /api/admin/orders?firstName=&lastName=&title=&type=&status=&userId= */
    public record All(String firstName, String lastName, String title, OrderType type,
                      OrderStatus status, Long userId) {
    }
}
