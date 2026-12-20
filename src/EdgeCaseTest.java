public class EdgeCaseTest {
    public static void main(String[] args) {
        OrderBook book = new OrderBook(null);

        // 1. Invalid inputs (zero/negative quantity or price)
        book.addOrder(new Order("BAD1", "Alice", OrderType.BUY, -50.0, 10));
        book.addOrder(new Order("BAD2", "Alice", OrderType.SELL, 100.0, 0));
        assert book.getTotalTrades() == 0 : "Invalid orders should not execute";

        // 2. Price-Time Priority tie-breaker (Bob arrives before Charlie at same price)
        book.addOrder(new Order("S1", "Bob", OrderType.SELL, 100.0, 5));
        book.addOrder(new Order("S2", "Charlie", OrderType.SELL, 100.0, 5));
        book.addOrder(new Order("B1", "Diana", OrderType.BUY, 100.0, 5));
        assert book.getTotalTrades() == 1 : "Should execute 1 trade";
        assert !book.cancelOrder("S1") : "Bob's filled order S1 should no longer be cancellable";
        assert book.cancelOrder("S2") : "Charlie's resting order S2 should still be open";

        // 3. Cancelling non-existent order
        assert !book.cancelOrder("DOES_NOT_EXIST") : "Non-existent order should return false";

        System.out.println("ALL EDGE-CASE ASSERTIONS PASSED!");
    }
}
