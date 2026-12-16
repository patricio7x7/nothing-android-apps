package com.nothing.stocks;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private WatchlistStore store;
    private Spinner spinnerWatchlists;
    private Button btnSetWidget;
    private Button btnDeleteList;
    private EditText inputTicker;
    private ListView listTickers;
    private TextView emptyView;
    private TextView txtStatus;
    private TickerAdapter adapter;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean suppressSpinnerCallback = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        store = new WatchlistStore(this);
        spinnerWatchlists = findViewById(R.id.spinner_watchlists);
        btnSetWidget = findViewById(R.id.btn_set_widget);
        btnDeleteList = findViewById(R.id.btn_delete_list);
        inputTicker = findViewById(R.id.input_ticker);
        listTickers = findViewById(R.id.list_tickers);
        emptyView = findViewById(R.id.empty_view);
        txtStatus = findViewById(R.id.txt_status);

        Button btnRefresh = findViewById(R.id.btn_refresh);
        Button btnNewList = findViewById(R.id.btn_new_list);
        Button btnAddTicker = findViewById(R.id.btn_add_ticker);

        adapter = new TickerAdapter();
        listTickers.setAdapter(adapter);
        listTickers.setEmptyView(emptyView);

        btnRefresh.setOnClickListener(v -> refreshActiveWatchlist());
        btnNewList.setOnClickListener(v -> promptNewWatchlist());
        btnAddTicker.setOnClickListener(v -> addTickerFromInput());

        inputTicker.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                addTickerFromInput();
                return true;
            }
            return false;
        });

        btnSetWidget.setOnClickListener(v -> {
            int active = store.getActiveIndex();
            store.setWidgetIndex(active);
            updateWidgetButtonState();
            StockWidgetProvider.notifyWidgetDataChanged(this);
            Toast.makeText(this, "Home Widget synced to this watchlist", Toast.LENGTH_SHORT).show();
        });

        btnDeleteList.setOnClickListener(v -> {
            int active = store.getActiveIndex();
            List<WatchlistStore.Watchlist> lists = store.getWatchlists();
            if (lists.size() <= 1) {
                Toast.makeText(this, "Keep at least one watchlist", Toast.LENGTH_SHORT).show();
                return;
            }
            String name = lists.get(active).name;
            new AlertDialog.Builder(this)
                    .setTitle("Delete Watchlist")
                    .setMessage("Delete \"" + name + "\"?")
                    .setPositiveButton("Delete", (d, w) -> {
                        store.deleteWatchlist(active);
                        refreshUI();
                        StockWidgetProvider.notifyWidgetDataChanged(this);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });

        spinnerWatchlists.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressSpinnerCallback) return;
                if (position != store.getActiveIndex()) {
                    store.setActiveIndex(position);
                    refreshTickerListOnly();
                    refreshActiveWatchlist();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        refreshUI();
        refreshActiveWatchlist();
    }

    private void refreshUI() {
        List<WatchlistStore.Watchlist> lists = store.getWatchlists();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < lists.size(); i++) {
            String label = lists.get(i).name;
            if (i == store.getWidgetIndex()) label += " ★";
            names.add(label);
        }

        suppressSpinnerCallback = true;
        ArrayAdapter<String> spAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, names) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(Color.WHITE);
                tv.setTextSize(15f);
                return tv;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
                tv.setTextColor(Color.WHITE);
                tv.setBackgroundColor(Color.parseColor("#1B1B1B"));
                tv.setPadding(24, 24, 24, 24);
                return tv;
            }
        };
        spAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerWatchlists.setAdapter(spAdapter);
        spinnerWatchlists.setSelection(store.getActiveIndex());
        suppressSpinnerCallback = false;

        refreshTickerListOnly();
    }

    private void refreshTickerListOnly() {
        updateWidgetButtonState();
        adapter.notifyDataSetChanged();
        updateStatusBar();
    }

    private void updateWidgetButtonState() {
        boolean isWidget = store.getActiveIndex() == store.getWidgetIndex();
        if (isWidget) {
            btnSetWidget.setText("★ Widget");
            btnSetWidget.setBackgroundResource(R.drawable.btn_red);
        } else {
            btnSetWidget.setText("Set Widget");
            btnSetWidget.setBackgroundResource(R.drawable.btn_dark);
        }
    }

    private void updateStatusBar() {
        long ts = store.getLastUpdated();
        if (ts > 0) {
            String timeStr = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(ts));
            txtStatus.setText("Updated " + timeStr + " • ↑ ↓ reorder • ✕ remove");
        } else {
            txtStatus.setText("↑ ↓ reorder • ✕ remove • Syncs to Home Widget");
        }
    }

    private void promptNewWatchlist() {
        final EditText et = new EditText(this);
        et.setHint("e.g. Tech, Crypto, AI");
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.GRAY);
        new AlertDialog.Builder(this)
                .setTitle("New Watchlist")
                .setView(et)
                .setPositiveButton("Create", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (!name.isEmpty()) {
                        store.addWatchlist(name);
                        refreshUI();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addTickerFromInput() {
        String sym = inputTicker.getText().toString().trim().toUpperCase(Locale.US);
        if (sym.isEmpty()) return;
        inputTicker.setText("");

        int active = store.getActiveIndex();
        if (!store.addTicker(active, sym)) {
            Toast.makeText(this, sym + " is already in this watchlist", Toast.LENGTH_SHORT).show();
            return;
        }
        refreshTickerListOnly();
        syncWidgetIfNeeded(active);

        new Thread(() -> {
            StockItem item = StockFetcher.fetchQuote(sym);
            mainHandler.post(() -> {
                if (item != null) {
                    store.saveQuote(item);
                    refreshTickerListOnly();
                    syncWidgetIfNeeded(active);
                } else {
                    Toast.makeText(MainActivity.this, "Added " + sym + " (quote unavailable)", Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    private void refreshActiveWatchlist() {
        int active = store.getActiveIndex();
        List<String> tickers = store.getWatchlists().get(active).tickers;
        if (tickers.isEmpty()) return;

        txtStatus.setText("Refreshing quotes...");
        new Thread(() -> {
            StockFetcher.fetchAll(tickers, store);
            mainHandler.post(() -> {
                refreshTickerListOnly();
                syncWidgetIfNeeded(active);
            });
        }).start();
    }

    private void syncWidgetIfNeeded(int modifiedIdx) {
        if (modifiedIdx == store.getWidgetIndex()) {
            StockWidgetProvider.notifyWidgetDataChanged(this);
        }
    }

    private class TickerAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return store.getWatchlists().get(store.getActiveIndex()).tickers.size();
        }

        @Override
        public String getItem(int position) {
            return store.getWatchlists().get(store.getActiveIndex()).tickers.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_ticker, parent, false);
            }

            TextView tvSymbol = convertView.findViewById(R.id.row_symbol);
            TextView tvName = convertView.findViewById(R.id.row_name);
            TextView tvPrice = convertView.findViewById(R.id.row_price);
            TextView tvChange = convertView.findViewById(R.id.row_change);
            Button btnUp = convertView.findViewById(R.id.btn_up);
            Button btnDown = convertView.findViewById(R.id.btn_down);
            Button btnRemove = convertView.findViewById(R.id.btn_remove);

            int active = store.getActiveIndex();
            List<String> tickers = store.getWatchlists().get(active).tickers;
            String sym = tickers.get(position);
            StockItem quote = store.getQuote(sym);

            tvSymbol.setText(sym);
            if (quote != null && quote.price > 0) {
                tvName.setText(quote.name);
                tvPrice.setText(String.format(Locale.US, "%.2f", quote.price));
                double pct = quote.getChangePercent();
                String sign = pct >= 0 ? "+" : "";
                tvChange.setText(String.format(Locale.US, "%s%.2f%%", sign, pct));
                int bgRes = pct > 0.005 ? R.drawable.pill_gain : (pct < -0.005 ? R.drawable.pill_loss : R.drawable.pill_flat);
                tvChange.setBackgroundResource(bgRes);
            } else {
                tvName.setText("Fetching...");
                tvPrice.setText("--");
                tvChange.setText("--");
                tvChange.setBackgroundResource(R.drawable.pill_flat);
            }

            btnUp.setEnabled(position > 0);
            btnUp.setAlpha(position > 0 ? 1.0f : 0.3f);
            btnUp.setOnClickListener(v -> {
                if (store.moveTicker(active, position, position - 1)) {
                    refreshTickerListOnly();
                    syncWidgetIfNeeded(active);
                }
            });

            btnDown.setEnabled(position < tickers.size() - 1);
            btnDown.setAlpha(position < tickers.size() - 1 ? 1.0f : 0.3f);
            btnDown.setOnClickListener(v -> {
                if (store.moveTicker(active, position, position + 1)) {
                    refreshTickerListOnly();
                    syncWidgetIfNeeded(active);
                }
            });

            btnRemove.setOnClickListener(v -> {
                if (store.removeTicker(active, position)) {
                    refreshTickerListOnly();
                    syncWidgetIfNeeded(active);
                }
            });

            return convertView;
        }
    }
}
