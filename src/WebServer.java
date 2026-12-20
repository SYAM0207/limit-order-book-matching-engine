import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class WebServer {
    private static final AtomicInteger ORDER_SEQ = new AtomicInteger(1);

    public static void main(String[] args) throws Exception {
        TradeLogger logger = new TradeLogger("trades_ledger.csv");
        OrderBook book = new OrderBook(logger);

        for (String user : List.of("Alice", "Bob", "Charlie", "Diana")) {
            book.registerUser(user, 100_000.0);
        }

        // Seed initial liquidity so the order book is non-empty on load
        book.addOrder(new Order("SEED-1", "Alice", OrderType.SELL, 103.0, 15));
        book.addOrder(new Order("SEED-2", "Bob", OrderType.SELL, 105.0, 20));
        book.addOrder(new Order("SEED-3", "Charlie", OrderType.BUY, 100.0, 12));
        book.addOrder(new Order("SEED-4", "Diana", OrderType.BUY, 98.0, 25));

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        // Serve web/index.html
        server.createContext("/", exchange -> {
            Path htmlPath = Path.of("..", "web", "index.html");
            if (!Files.exists(htmlPath)) {
                htmlPath = Path.of("web", "index.html");
            }
            byte[] bytes = Files.readAllBytes(htmlPath);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        // GET /api/state
        server.createContext("/api/state", exchange -> {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String json = buildStateJson(book);
            sendJson(exchange, 200, json);
        });

        // POST /api/order
        server.createContext("/api/order", exchange -> {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String body = readBody(exchange.getRequestBody());
            String userId = extractString(body, "userId", "Alice");
            String typeStr = extractString(body, "type", "BUY");
            double price = extractDouble(body, "price", 100.0);
            int qty = extractInt(body, "quantity", 1);

            String orderId = "WEB-" + ORDER_SEQ.getAndIncrement();
            OrderType type = "SELL".equalsIgnoreCase(typeStr) ? OrderType.SELL : OrderType.BUY;
            book.addOrder(new Order(orderId, userId, type, price, qty));

            sendJson(exchange, 200, "{\"status\":\"ok\",\"orderId\":\"" + orderId + "\"}");
        });

        // POST /api/cancel
        server.createContext("/api/cancel", exchange -> {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String body = readBody(exchange.getRequestBody());
            String orderId = extractString(body, "orderId", "");
            boolean cancelled = book.cancelOrder(orderId);
            sendJson(exchange, 200, "{\"cancelled\":" + cancelled + "}");
        });

        server.start();
        System.out.println("Trading UI running at http://localhost:8080");
    }

    private static String buildStateJson(OrderBook book) {
        double lastPrice = book.getLastTradedPrice();
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"lastPrice\":").append(lastPrice).append(",");
        sb.append("\"totalTrades\":").append(book.getTotalTrades()).append(",");

        sb.append("\"bids\":[");
        appendOrders(sb, book.getTopBids(8));
        sb.append("],");

        sb.append("\"asks\":[");
        appendOrders(sb, book.getTopAsks(8));
        sb.append("],");

        sb.append("\"trades\":[");
        List<Trade> trades = book.getRecentTrades(15);
        for (int i = 0; i < trades.size(); i++) {
            Trade t = trades.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"buyId\":\"").append(esc(t.getBuyOrderId()))
              .append("\",\"sellId\":\"").append(esc(t.getSellOrderId()))
              .append("\",\"price\":").append(t.getPrice())
              .append(",\"qty\":").append(t.getQuantity()).append("}");
        }
        sb.append("],");

        sb.append("\"portfolios\":[");
        int idx = 0;
        for (Map.Entry<String, Portfolio> e : book.getPortfoliosSnapshot().entrySet()) {
            Portfolio p = e.getValue();
            if (idx++ > 0) sb.append(",");
            double unreal = p.getUnrealizedPnL(lastPrice);
            sb.append("{\"user\":\"").append(esc(p.getUserId()))
              .append("\",\"cash\":").append(p.getCashBalance())
              .append(",\"shares\":").append(p.getNetShares())
              .append(",\"realized\":").append(p.getRealizedPnL())
              .append(",\"unrealized\":").append(unreal).append("}");
        }
        sb.append("]}");
        return sb.toString();
    }

    private static void appendOrders(StringBuilder sb, List<Order> orders) {
        for (int i = 0; i < orders.size(); i++) {
            Order o = orders.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"id\":\"").append(esc(o.getOrderId()))
              .append("\",\"user\":\"").append(esc(o.getUserId()))
              .append("\",\"price\":").append(o.getPrice())
              .append(",\"qty\":").append(o.getQuantity()).append("}");
        }
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String readBody(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static String extractString(String json, String key, String def) {
        String marker = "\"" + key + "\"";
        int i = json.indexOf(marker);
        if (i < 0) return def;
        int colon = json.indexOf(':', i);
        int q1 = json.indexOf('"', colon + 1);
        int q2 = json.indexOf('"', q1 + 1);
        return (q1 >= 0 && q2 > q1) ? json.substring(q1 + 1, q2) : def;
    }

    private static double extractDouble(String json, String key, double def) {
        String raw = extractRawNumber(json, key);
        try { return raw == null ? def : Double.parseDouble(raw); } catch (Exception e) { return def; }
    }

    private static int extractInt(String json, String key, int def) {
        String raw = extractRawNumber(json, key);
        try { return raw == null ? def : Integer.parseInt(raw); } catch (Exception e) { return def; }
    }

    private static String extractRawNumber(String json, String key) {
        String marker = "\"" + key + "\"";
        int i = json.indexOf(marker);
        if (i < 0) return null;
        int colon = json.indexOf(':', i);
        int start = colon + 1;
        while (start < json.length() && !Character.isDigit(json.charAt(start)) && json.charAt(start) != '-') start++;
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.')) end++;
        return start < end ? json.substring(start, end) : null;
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}

