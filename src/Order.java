public class Order {
    private final String orderId;
    private final String userId;
    private final OrderType type;
    private final double price;
    private int quantity;
    private final long timestamp;

    public Order(String orderId, String userId, OrderType type, double price, int quantity) {
        this.orderId = orderId;
        this.userId = userId;
        this.type = type;
        this.price = price;
        this.quantity = quantity;
        this.timestamp = System.nanoTime();
    }

    public String getOrderId() { return orderId; }
    public String getUserId() { return userId; }
    public OrderType getType() { return type; }
    public double getPrice() { return price; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public long getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("[%s] %s %d @ $%.2f (ID: %s)", type, userId, quantity, price, orderId);
    }
}
