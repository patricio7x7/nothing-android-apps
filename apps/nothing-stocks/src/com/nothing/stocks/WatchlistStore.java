package com.nothing.stocks;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class WatchlistStore {
    private static final String PREFS_NAME = "nothing_stocks_prefs";
    private static final String KEY_WATCHLISTS = "watchlists";
    private static final String KEY_ACTIVE_IDX = "active_idx";
    private static final String KEY_WIDGET_IDX = "widget_idx";
    private static final String KEY_QUOTES = "quotes";
    private static final String KEY_LAST_UPDATED = "last_updated";

    public static class Watchlist {
        public String name;
        public List<String> tickers;

        public Watchlist(String name, List<String> tickers) {
            this.name = name;
            this.tickers = tickers;
        }
    }

    private final SharedPreferences prefs;

    public WatchlistStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        ensureDefaults();
    }

    private void ensureDefaults() {
        if (!prefs.contains(KEY_WATCHLISTS)) {
            JSONArray arr = new JSONArray();
            try {
                JSONObject main = new JSONObject();
                main.put("name", "Main Watchlist");
                JSONArray tickers = new JSONArray();
                tickers.put("AAPL");
                tickers.put("NVDA");
                tickers.put("TSLA");
                tickers.put("NET");
                tickers.put("SPY");
                main.put("tickers", tickers);
                arr.put(main);
            } catch (Exception ignored) {
            }
            prefs.edit()
                    .putString(KEY_WATCHLISTS, arr.toString())
                    .putInt(KEY_ACTIVE_IDX, 0)
                    .putInt(KEY_WIDGET_IDX, 0)
                    .apply();
        }
    }

    public synchronized List<Watchlist> getWatchlists() {
        List<Watchlist> result = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_WATCHLISTS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                String name = obj.optString("name", "Watchlist " + (i + 1));
                JSONArray tArr = obj.optJSONArray("tickers");
                List<String> tickers = new ArrayList<>();
                if (tArr != null) {
                    for (int j = 0; j < tArr.length(); j++) {
                        String sym = tArr.optString(j, "").trim().toUpperCase();
                        if (!sym.isEmpty()) tickers.add(sym);
                    }
                }
                result.add(new Watchlist(name, tickers));
            }
        } catch (Exception ignored) {
        }
        if (result.isEmpty()) {
            List<String> fallback = new ArrayList<>();
            fallback.add("AAPL");
            fallback.add("NVDA");
            result.add(new Watchlist("Main Watchlist", fallback));
        }
        return result;
    }

    private synchronized void saveWatchlists(List<Watchlist> lists) {
        JSONArray arr = new JSONArray();
        for (Watchlist wl : lists) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("name", wl.name);
                JSONArray tArr = new JSONArray();
                for (String t : wl.tickers) {
                    tArr.put(t);
                }
                obj.put("tickers", tArr);
                arr.put(obj);
            } catch (Exception ignored) {
            }
        }
        prefs.edit().putString(KEY_WATCHLISTS, arr.toString()).apply();
    }

    public synchronized int getActiveIndex() {
        int idx = prefs.getInt(KEY_ACTIVE_IDX, 0);
        int size = getWatchlists().size();
        if (idx < 0 || idx >= size) return 0;
        return idx;
    }

    public synchronized void setActiveIndex(int idx) {
        prefs.edit().putInt(KEY_ACTIVE_IDX, Math.max(0, idx)).apply();
    }

    public synchronized int getWidgetIndex() {
        int idx = prefs.getInt(KEY_WIDGET_IDX, 0);
        int size = getWatchlists().size();
        if (idx < 0 || idx >= size) return 0;
        return idx;
    }

    public synchronized void setWidgetIndex(int idx) {
        prefs.edit().putInt(KEY_WIDGET_IDX, Math.max(0, idx)).apply();
    }

    public synchronized Watchlist getWidgetWatchlist() {
        List<Watchlist> lists = getWatchlists();
        int idx = getWidgetIndex();
        return lists.get(idx);
    }

    public synchronized int addWatchlist(String name) {
        List<Watchlist> lists = getWatchlists();
        lists.add(new Watchlist(name.trim(), new ArrayList<>()));
        saveWatchlists(lists);
        int newIdx = lists.size() - 1;
        setActiveIndex(newIdx);
        return newIdx;
    }

    public synchronized boolean deleteWatchlist(int idx) {
        List<Watchlist> lists = getWatchlists();
        if (lists.size() <= 1 || idx < 0 || idx >= lists.size()) return false;
        lists.remove(idx);
        saveWatchlists(lists);
        int active = getActiveIndex();
        if (active >= lists.size()) setActiveIndex(lists.size() - 1);
        int widget = getWidgetIndex();
        if (widget == idx) setWidgetIndex(0);
        else if (widget > idx) setWidgetIndex(widget - 1);
        return true;
    }

    public synchronized boolean addTicker(int wlIdx, String symbol) {
        String clean = symbol.trim().toUpperCase();
        if (clean.isEmpty()) return false;
        List<Watchlist> lists = getWatchlists();
        if (wlIdx < 0 || wlIdx >= lists.size()) return false;
        List<String> tickers = lists.get(wlIdx).tickers;
        if (tickers.contains(clean)) return false;
        tickers.add(clean);
        saveWatchlists(lists);
        return true;
    }

    public synchronized boolean removeTicker(int wlIdx, int pos) {
        List<Watchlist> lists = getWatchlists();
        if (wlIdx < 0 || wlIdx >= lists.size()) return false;
        List<String> tickers = lists.get(wlIdx).tickers;
        if (pos < 0 || pos >= tickers.size()) return false;
        tickers.remove(pos);
        saveWatchlists(lists);
        return true;
    }

    public synchronized boolean moveTicker(int wlIdx, int fromPos, int toPos) {
        List<Watchlist> lists = getWatchlists();
        if (wlIdx < 0 || wlIdx >= lists.size()) return false;
        List<String> tickers = lists.get(wlIdx).tickers;
        if (fromPos < 0 || fromPos >= tickers.size() || toPos < 0 || toPos >= tickers.size()) return false;
        String item = tickers.remove(fromPos);
        tickers.add(toPos, item);
        saveWatchlists(lists);
        return true;
    }

    public synchronized StockItem getQuote(String symbol) {
        try {
            JSONObject quotes = new JSONObject(prefs.getString(KEY_QUOTES, "{}"));
            return StockItem.fromJson(quotes.optJSONObject(symbol.toUpperCase()));
        } catch (Exception e) {
            return null;
        }
    }

    public synchronized void saveQuote(StockItem item) {
        if (item == null) return;
        try {
            JSONObject quotes = new JSONObject(prefs.getString(KEY_QUOTES, "{}"));
            quotes.put(item.symbol.toUpperCase(), item.toJson());
            prefs.edit()
                    .putString(KEY_QUOTES, quotes.toString())
                    .putLong(KEY_LAST_UPDATED, System.currentTimeMillis())
                    .apply();
        } catch (Exception ignored) {
        }
    }

    public synchronized long getLastUpdated() {
        return prefs.getLong(KEY_LAST_UPDATED, 0L);
    }
}
