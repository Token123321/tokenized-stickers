/* SPDX-License-Identifier: GPL-2.0-or-later */
package org.telegram.ui.Components;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.TreeMap;

/** Public USD data only. No account, device or chat parameters. */
final class UtyaMarket {
    static final long PACK = 773947703670341644L;
    static final String TOKEN = "EQBaCgUwOoc6gHCNln_oJzb0mVs79YG7wYoavh-o1ItaneLA";
    static final String POOL = "EQCO9NDT4Il25_4ZpHIOgMAUbRJvpsI9pLzqhD8X7eTVB7X_";
    static final String PRICE = "https://api.dexscreener.com/token-pairs/v1/ton/" + TOKEN;
    static final String CHART = "https://api.geckoterminal.com/api/v2/networks/ton/pools/" + POOL
            + "/ohlcv/hour?limit=25&currency=usd&include_empty_intervals=true&token=base";

    static final class Quote {
        final String price, change;
        final boolean down;
        Quote(double usd, double delta) {
            price = String.format(Locale.US, "$%.5f", usd);
            change = String.format(Locale.US, "%+.2f%% · 24h", delta);
            down = delta < 0;
        }
    }

    static boolean matches(long id, boolean dark) {
        return dark && id == PACK;
    }

    static Quote quote(String body) throws Exception {
        JSONArray pairs = new JSONArray(body);
        for (int i = 0; i < pairs.length(); i++) {
            JSONObject p = pairs.optJSONObject(i);
            if (p == null || !"ton".equals(p.optString("chainId")) ||
                    !POOL.equals(p.optString("pairAddress")) ||
                    !TOKEN.equals(p.getJSONObject("baseToken").optString("address"))) continue;
            double price = p.getDouble("priceUsd");
            double delta = p.getJSONObject("priceChange").getDouble("h24");
            if (price > 0 && price < Double.POSITIVE_INFINITY && Math.abs(delta) < Double.POSITIVE_INFINITY)
                return new Quote(price, delta);
        }
        throw new IllegalArgumentException("No matching UTYA pool");
    }

    static double[] chart(String body) throws Exception {
        JSONArray rows = new JSONObject(body).getJSONObject("data").getJSONObject("attributes")
                .getJSONArray("ohlcv_list");
        TreeMap<Long, Double> sorted = new TreeMap<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONArray row = rows.optJSONArray(i);
            if (row == null) continue;
            long time = row.optLong(0);
            double close = row.optDouble(4);
            if (time > 0 && close > 0 && close < Double.POSITIVE_INFINITY) sorted.put(time, close);
        }
        if (sorted.size() < 2) throw new IllegalArgumentException("Missing history");
        double[] values = new double[sorted.size()];
        int index = 0;
        for (Double value : sorted.values()) values[index++] = value;
        return values;
    }

    static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(7000);
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setRequestProperty("Accept", "application/json");
        try {
            if (c.getResponseCode() != 200) throw new java.io.IOException("No market data");
            try (InputStream input = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int n; (n = input.read(buffer)) != -1;) {
                    if (out.size() + n > 1048576) throw new java.io.IOException("Response too large");
                    out.write(buffer, 0, n);
                }
                return out.toString("UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }
}
