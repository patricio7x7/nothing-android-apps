package com.nothing.stocks;

import org.json.JSONObject;

public class StockItem {
    public final String symbol;
    public final String name;
    public final double price;
    public final double prevClose;
    public final String currency;
    public final long updatedAt;

    public StockItem(String symbol, String name, double price, double prevClose, String currency, long updatedAt) {
        this.symbol = symbol;
        this.name = name != null && !name.isEmpty() ? name : symbol;
        this.price = price;
        this.prevClose = prevClose > 0 ? prevClose : price;
        this.currency = currency != null ? currency : "USD";
        this.updatedAt = updatedAt;
    }

    public double getChange() {
        return price - prevClose;
    }

    public double getChangePercent() {
        if (prevClose <= 0) return 0.0;
        return ((price - prevClose) / prevClose) * 100.0;
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("symbol", symbol);
            obj.put("name", name);
            obj.put("price", price);
            obj.put("prevClose", prevClose);
            obj.put("currency", currency);
            obj.put("updatedAt", updatedAt);
        } catch (Exception ignored) {
        }
        return obj;
    }

    public static StockItem fromJson(JSONObject obj) {
        if (obj == null) return null;
        String sym = obj.optString("symbol", "");
        if (sym.isEmpty()) return null;
        return new StockItem(
                sym,
                obj.optString("name", sym),
                obj.optDouble("price", 0.0),
                obj.optDouble("prevClose", 0.0),
                obj.optString("currency", "USD"),
                obj.optLong("updatedAt", 0L)
        );
    }
}
