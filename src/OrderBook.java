import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public class OrderBook {
    private final PriorityQueue<Order> buyOrders = new PriorityQueue<>((a, b) -> {
        if (b.getPrice() != a.getPrice()) {
            return Double.compare(b.getPrice(), a.getPrice());
        }
        return Long.compare(a.getTimestamp(), b.getTimestamp());
    });

    private final PriorityQueue<Order> sellOrders = new PriorityQueue<>((a, b) -> {
        if (a.getPrice() != b.getPrice()) {
            return Double.compare(a.getPrice(), b.getPrice());
        }
        return Long.compare(a.getTimestamp(), b.getTimestamp());
    });

    private final Map<String, Order> orderMap = new HashMap<>();
    private final List<Trade> tradeHistory = new ArrayList<>();
    private final Map<String, Portfolio> portfolios = new ConcurrentHashMap<>();
    private final ReentrantLock bookLock = new ReentrantLock();
    private final TradeLogger tradeLogger;
    private double lastTradedPrice = 100.0;

    public OrderBook(TradeLogger tradeLogger) {
        this.tradeLogger = tradeLogger;
    }

    public void registerUser(String userId, double initialCash) {
        portfolios.putIfAbsent(userId, new Portfolio(userId, initialCash));
    }

    public void addOrder(Order order) {
        // Edge-case validation
        if (order == null || order.getQuantity() <= 0 || order.getPrice() <= 0) {
            return;
        }

        bookLock.lock(); // Acquire lock before touching heaps or orderMap
        try {
            portfolios.putIfAbsent(order.getUserId(), new Portfolio(order.getUserId(), 100_000.0));
            orderMap.put(order.getOrderId(), order);

            if (order.getType() == OrderType.BUY) {
                buyOrders.add(order);
            } else {
                sellOrders.add(order);
            }
            matchOrders();
        } finally {
            bookLock.unlock(); // Always release lock
        }
    }

    public boolean cancelOrder(String orderId) {
        bookLock.lock();
        try {
            Order order = orderMap.remove(orderId);
            if (order == null || order.getQuantity() == 0) {
                return false;
            }
            order.setQuantity(0); // O(1) lazy deletion
            return true;
        } finally {
            bookLock.unlock();
        }
    }

    private void matchOrders() {
        while (!buyOrders.isEmpty() && !sellOrders.isEmpty()) {
            Order topBuy = buyOrders.peek();
            Order topSell = sellOrders.peek();

            if (topBuy.getQuantity() == 0) {
                buyOrders.poll();
                continue;
            }
            if (topSell.getQuantity() == 0) {
                sellOrders.poll();
                continue;
            }

            if (topBuy.getPrice() >= topSell.getPrice()) {
                int matchedQty = Math.min(topBuy.getQuantity(), topSell.getQuantity());
                double executionPrice = topSell.getPrice();
                lastTradedPrice = executionPrice;

                Trade trade = new Trade(topBuy.getOrderId(), topSell.getOrderId(), executionPrice, matchedQty);
                tradeHistory.add(trade);

                // Update buyer & seller P&L portfolios
                Portfolio buyer = portfolios.get(topBuy.getUserId());
                Portfolio seller = portfolios.get(topSell.getUserId());
                if (buyer != null) buyer.recordBuy(matchedQty, executionPrice);
                if (seller != null) seller.recordSell(matchedQty, executionPrice);

                // Log trade to CSV
                if (tradeLogger != null) {
                    tradeLogger.logTrade(trade);
                }

                topBuy.setQuantity(topBuy.getQuantity() - matchedQty);
                topSell.setQuantity(topSell.getQuantity() - matchedQty);

                if (topBuy.getQuantity() == 0) {
                    buyOrders.poll();
                    orderMap.remove(topBuy.getOrderId());
                }
                if (topSell.getQuantity() == 0) {
                    sellOrders.poll();
                    orderMap.remove(topSell.getOrderId());
                }
            } else {
                break;
            }
        }
    }

    public List<Order> getTopBids(int limit) {
        bookLock.lock();
        try {
            List<Order> copy = new ArrayList<>(buyOrders);
            copy.removeIf(o -> o.getQuantity() == 0);
            copy.sort((a, b) -> {
                if (Double.compare(b.getPrice(), a.getPrice()) != 0) {
                    return Double.compare(b.getPrice(), a.getPrice());
                }
                return Long.compare(a.getTimestamp(), b.getTimestamp());
            });
            return new ArrayList<>(copy.subList(0, Math.min(limit, copy.size())));
        } finally {
            bookLock.unlock();
        }
    }

    public List<Order> getTopAsks(int limit) {
        bookLock.lock();
        try {
            List<Order> copy = new ArrayList<>(sellOrders);
            copy.removeIf(o -> o.getQuantity() == 0);
            copy.sort((a, b) -> {
                if (Double.compare(a.getPrice(), b.getPrice()) != 0) {
                    return Double.compare(a.getPrice(), b.getPrice());
                }
                return Long.compare(a.getTimestamp(), b.getTimestamp());
            });
            return new ArrayList<>(copy.subList(0, Math.min(limit, copy.size())));
        } finally {
            bookLock.unlock();
        }
    }

    public List<Trade> getRecentTrades(int limit) {
        bookLock.lock();
        try {
            int size = tradeHistory.size();
            int from = Math.max(0, size - limit);
            return new ArrayList<>(tradeHistory.subList(from, size));
        } finally {
            bookLock.unlock();
        }
    }

    public Map<String, Portfolio> getPortfoliosSnapshot() {
        return new ConcurrentHashMap<>(portfolios);
    }

    public double getLastTradedPrice() {
        bookLock.lock();
        try {
            return lastTradedPrice;
        } finally {
            bookLock.unlock();
        }
    }

    public int getTotalTrades() {
        bookLock.lock();
        try {
            return tradeHistory.size();
        } finally {
            bookLock.unlock();
        }
    }

    public void printPortfolios() {
        System.out.println("\n--- FINAL PORTFOLIO P&L SUMMARY (Last Price: $" + String.format("%.2f", lastTradedPrice) + ") ---");
        for (Portfolio p : portfolios.values()) {
            System.out.printf("%s | Unrealized P&L: $%8.2f%n", p, p.getUnrealizedPnL(lastTradedPrice));
        }
    }
}
