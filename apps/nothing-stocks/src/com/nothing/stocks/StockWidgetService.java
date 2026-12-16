package com.nothing.stocks;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class StockWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new StockRemoteViewsFactory(this.getApplicationContext());
    }

    private static class StockRemoteViewsFactory implements RemoteViewsFactory {
        private final Context context;
        private List<String> tickers = new ArrayList<>();
        private WatchlistStore store;

        StockRemoteViewsFactory(Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {
            store = new WatchlistStore(context);
        }

        @Override
        public void onDataSetChanged() {
            if (store == null) store = new WatchlistStore(context);
            tickers = store.getWidgetWatchlist().tickers;
        }

        @Override
        public void onDestroy() {
            tickers.clear();
        }

        @Override
        public int getCount() {
            return tickers.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= tickers.size()) return null;
            String sym = tickers.get(position);
            StockItem item = store.getQuote(sym);

            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_item);
            rv.setTextViewText(R.id.widget_item_symbol, sym);

            if (item != null && item.price > 0) {
                rv.setTextViewText(R.id.widget_item_price, String.format(Locale.US, "%.2f", item.price));
                double pct = item.getChangePercent();
                String sign = pct >= 0 ? "+" : "";
                rv.setTextViewText(R.id.widget_item_change, String.format(Locale.US, "%s%.2f%%", sign, pct));
                int bgRes = pct > 0.005 ? R.drawable.pill_gain : (pct < -0.005 ? R.drawable.pill_loss : R.drawable.pill_flat);
                rv.setInt(R.id.widget_item_change, "setBackgroundResource", bgRes);
            } else {
                rv.setTextViewText(R.id.widget_item_price, "--");
                rv.setTextViewText(R.id.widget_item_change, "--");
                rv.setInt(R.id.widget_item_change, "setBackgroundResource", R.drawable.pill_flat);
            }

            Intent fillIn = new Intent();
            rv.setOnClickFillInIntent(R.id.widget_item_root, fillIn);
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }
}
