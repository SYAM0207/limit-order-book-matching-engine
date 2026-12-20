public class Portfolio {
    private final String userId;
    private double cashBalance;
    private int netShares;       // Positive = Long, Negative = Short
    private double avgEntryPrice;
    private double realizedPnL;

    public Portfolio(String userId, double initialCash) {
        this.userId = userId;
        this.cashBalance = initialCash;
        this.netShares = 0;
        this.avgEntryPrice = 0.0;
        this.realizedPnL = 0.0;
    }

    public synchronized void recordBuy(int qty, double price) {
        cashBalance -= qty * price;

        if (netShares < 0) {
            int shortQty = Math.abs(netShares);
            int coverQty = Math.min(shortQty, qty);
            realizedPnL += (avgEntryPrice - price) * coverQty;

            int remainingBuy = qty - coverQty;
            netShares += qty;

            if (remainingBuy > 0) {
                // Flipped from short to long
                avgEntryPrice = price;
            } else if (netShares == 0) {
                avgEntryPrice = 0.0;
            }
        } else {
            double totalCost = (netShares * avgEntryPrice) + (qty * price);
            netShares += qty;
            avgEntryPrice = netShares > 0 ? totalCost / netShares : 0.0;
        }
    }

    public synchronized void recordSell(int qty, double price) {
        cashBalance += qty * price;

        if (netShares > 0) {
            int closeQty = Math.min(netShares, qty);
            realizedPnL += (price - avgEntryPrice) * closeQty;

            int remainingSell = qty - closeQty;
            netShares -= qty;

            if (remainingSell > 0) {
                // Flipped from long to short
                avgEntryPrice = price;
            } else if (netShares == 0) {
                avgEntryPrice = 0.0;
            }
        } else {
            int shortQty = Math.abs(netShares);
            double totalProceeds = (shortQty * avgEntryPrice) + (qty * price);
            netShares -= qty;
            int newShortQty = Math.abs(netShares);
            avgEntryPrice = newShortQty > 0 ? totalProceeds / newShortQty : 0.0;
        }
    }

    public synchronized double getUnrealizedPnL(double currentMarketPrice) {
        if (netShares == 0) return 0.0;
        if (netShares > 0) {
            return (currentMarketPrice - avgEntryPrice) * netShares;
        } else {
            return (avgEntryPrice - currentMarketPrice) * Math.abs(netShares);
        }
    }

    public synchronized String getUserId() { return userId; }
    public synchronized double getCashBalance() { return cashBalance; }
    public synchronized int getNetShares() { return netShares; }
    public synchronized double getRealizedPnL() { return realizedPnL; }

    @Override
    public synchronized String toString() {
        return String.format("User: %-8s | Cash: $%10.2f | Net Shares: %4d | Realized P&L: $%8.2f",
                userId, cashBalance, netShares, realizedPnL);
    }
}
