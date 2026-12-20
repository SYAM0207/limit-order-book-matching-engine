# Real-Time Limit Order Book & Trade Matching Engine (Java)

A multi-threaded limit order book and trade matching engine implementing **Price-Time Priority (FIFO)** execution, $O(\log n)$ order insertion, $O(1)$ lazy order cancellation, real-time portfolio P&L settlement, CSV trade-ledger logging, and an interactive web trading terminal.

## Key Features
* **Price-Time Priority Matching:** Max-Heap (`PriorityQueue`) for Buy orders and Min-Heap (`PriorityQueue`) for Sell orders with nanosecond timestamp tie-breaking (`System.nanoTime()`).
* **$O(1)$ Lookup & Cancellation:** `HashMap<String, Order>` combined with lazy deletion (`quantity = 0`) avoids linear heap scans.
* **Thread-Safe Ingestion:** `ReentrantLock` ensures atomic matching and portfolio settlement across concurrent threads (`10,000` orders processed in `~173 ms`).
* **Portfolio P&L & Trade Ledger:** Tracks cash balances, long/short positions, realized/unrealized P&L, and logs all trades to `trades_ledger.csv`.
* **Web Dashboard:** Built-in Java `HttpServer` serving JSON endpoints (`/api/state`, `/api/order`, `/api/cancel`) to a live HTML/CSS/JS trading UI.

## How to Run
### 1. Run the Live Web Trading UI
```bash
cd src
javac *.java
java WebServer
