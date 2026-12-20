import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Main {
    public static void main(String[] args) throws Exception {
        String ledgerFile = "trades_ledger.csv";

        try (TradeLogger logger = new TradeLogger(ledgerFile)) {
            OrderBook book = new OrderBook(logger);
            String[] traders = {"Alice", "Bob", "Charlie", "Diana"};
            for (String trader : traders) {
                book.registerUser(trader, 100_000.00);
            }

            int numThreads = 8;
            int totalOrders = 10_000;
            ExecutorService executor = Executors.newFixedThreadPool(numThreads);
            CountDownLatch latch = new CountDownLatch(totalOrders);

            long startTime = System.nanoTime();

            for (int i = 0; i < totalOrders; i++) {
                final int orderNum = i;
                executor.submit(() -> {
                    try {
                        Random rand = new Random();
                        String trader = traders[rand.nextInt(traders.length)];
                        OrderType type = rand.nextBoolean() ? OrderType.BUY : OrderType.SELL;
                        double price = 98.0 + rand.nextInt(6); // Prices between $98 and $103
                        int qty = 1 + rand.nextInt(10);
                        String orderId = "ORD-" + orderNum;

                        book.addOrder(new Order(orderId, trader, type, price, qty));

                        // Simulate 15% order cancellations
                        if (orderNum % 7 == 0) {
                            book.cancelOrder(orderId);
                        }
                    } finally {
                        latch.countDown();
                    }
                });
            }

            latch.await(); // Wait for all 10,000 orders to complete
            executor.shutdown();

            long elapsedMs = (System.nanoTime() - startTime) / 1_000_000;
            System.out.println("=== SIMULATION COMPLETE ===");
            System.out.println("Processed " + totalOrders + " concurrent orders in " + elapsedMs + " ms");
            System.out.println("Total Trades Executed: " + book.getTotalTrades());
            System.out.println("Trade ledger saved to: " + ledgerFile);

            book.printPortfolios();
        }
    }
}
