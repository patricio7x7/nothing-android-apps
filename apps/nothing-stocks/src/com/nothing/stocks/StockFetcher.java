package com.nothing.stocks;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class StockFetcher {
    private static final String BASE_URL = "https://query1.finance.yahoo.com/v8/finance/chart/";

    public static StockItem fetchQuote(String symbol) {
        HttpURLConnection conn = null;
        try {
            String encoded = URLEncoder.encode(symbol.trim().toUpperCase(), "UTF-8");
            URL url = new URL(BASE_URL + encoded + "?interval=1d&range=1d");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android 14; Mobile)");

            int code = conn.getResponseCode();
            if (code != 200) return null;

            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();

            JSONObject root = new JSONObject(sb.toString());
            JSONObject chart = root.optJSONObject("chart");
            if (chart == null) return null;
            JSONArray results = chart.optJSONArray("result");
            if (results == null || results.length() == 0) return null;
            JSONObject meta = results.getJSONObject(0).optJSONObject("meta");
            if (meta == null) return null;

            String sym = meta.optString("symbol", symbol.toUpperCase());
            String name = meta.optString("shortName", "");
            if (name.isEmpty()) name = meta.optString("longName", sym);
            double price = meta.optDouble("regularMarketPrice", Double.NaN);
            if (Double.isNaN(price)) return null;

            double prevClose = price;
            if (meta.has("chartPreviousClose") && !meta.isNull("chartPreviousClose")) {
                prevClose = meta.optDouble("chartPreviousClose", price);
            } else if (meta.has("previousClose") && !meta.isNull("previousClose")) {
                prevClose = meta.optDouble("previousClose", price);
            }
            String currency = meta.optString("currency", "USD");

            return new StockItem(sym, name, price, prevClose, currency, System.currentTimeMillis());
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void fetchAll(List<String> symbols, WatchlistStore store) {
        if (symbols == null || symbols.isEmpty()) return;
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<StockItem>> futures = new ArrayList<>();
        for (final String sym : symbols) {
            futures.add(pool.submit(() -> fetchQuote(sym)));
        }
        for (Future<StockItem> f : futures) {
            try {
                StockItem item = f.get();
                if (item != null) {
                    store.saveQuote(item);
                }
            } catch (Exception ignored) {
            }
        }
        pool.shutdown();
    }
}
