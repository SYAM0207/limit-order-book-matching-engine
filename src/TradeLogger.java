import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;

public class TradeLogger implements AutoCloseable {
    private final BufferedWriter writer;

    public TradeLogger(String filePath) throws IOException {
        this.writer = new BufferedWriter(new FileWriter(filePath, false));
        writer.write("Timestamp,BuyOrderID,SellOrderID,Price,Quantity\n");
        writer.flush();
    }

    public synchronized void logTrade(Trade trade) {
        try {
            String row = String.format("%d,%s,%s,%.2f,%d%n",
                    trade.getTimestamp(),
                    trade.getBuyOrderId(),
                    trade.getSellOrderId(),
                    trade.getPrice(),
                    trade.getQuantity());
            writer.write(row);
        } catch (IOException e) {
            System.err.println("Failed to log trade: " + e.getMessage());
        }
    }

    @Override
    public synchronized void close() throws IOException {
        writer.flush();
        writer.close();
    }
}
