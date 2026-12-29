/* SPDX-License-Identifier: GPL-2.0-or-later */
package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared subscription for the keyboard header, pack and read-only pair sheet. */
public final class UtyaQuoteView extends View {
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Set<UtyaQuoteView> visible = new HashSet<>();
    private static UtyaMarket.Quote current;
    private static double[] history;
    private static long nextPrice, nextChart, lastPrice, lastChart;
    private static boolean fetching;
    private static final Runnable refresh = UtyaQuoteView::refreshVisible;

    public static boolean matches(long id, Theme.ResourcesProvider theme) {
        return UtyaMarket.matches(id, theme == null ? Theme.isCurrentThemeDark() : theme.isDark());
    }

    private static void refreshVisible() {
        main.removeCallbacks(refresh);
        if (visible.isEmpty() || fetching) return;
        long now = SystemClock.elapsedRealtime();
        if (now < nextPrice) {
            main.postDelayed(refresh, nextPrice - now);
            return;
        }
        fetching = true;
        nextPrice = now + 30000;
        boolean loadChart = now >= nextChart;
        new Thread(() -> {
            UtyaMarket.Quote quote = null;
            double[] candles = null;
            try { quote = UtyaMarket.quote(UtyaMarket.get(UtyaMarket.PRICE)); }
            catch (Exception ignored) { /* Stale data expires below. */ }
            if (loadChart) {
                try { candles = UtyaMarket.chart(UtyaMarket.get(UtyaMarket.CHART)); }
                catch (Exception ignored) { /* A missing chart never becomes a synthetic line. */ }
            }
            final UtyaMarket.Quote result = quote;
            final double[] chart = candles;
            main.post(() -> {
                fetching = false;
                long time = SystemClock.elapsedRealtime();
                if (result != null) { current = result; lastPrice = time; }
                if (chart != null) { history = chart; lastChart = time; }
                if (loadChart) nextChart = time + (chart == null ? 60000 : 300000);
                for (UtyaQuoteView view : new ArrayList<>(visible)) view.update();
                refreshVisible();
            });
        }, "UtyaQuote").start();
    }

    private final Theme.ResourcesProvider theme;
    private final boolean compact, detail;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private boolean attached;

    public UtyaQuoteView(Context context, Theme.ResourcesProvider theme, boolean compact) {
        this(context, theme, compact, false);
    }

    private UtyaQuoteView(Context context, Theme.ResourcesProvider theme, boolean compact, boolean detail) {
        super(context);
        this.theme = theme;
        this.compact = compact;
        this.detail = detail;
        if (!compact && !detail) setOnClickListener(v -> {
            if (matches(UtyaMarket.PACK, theme)) {
                new BottomSheet.Builder(context, false, theme)
                    .setTitle("UTYA / USD", true)
                    .setCustomView(new UtyaQuoteView(context, theme, false, true)).show();
            }
        });
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), detail ? dp(260) : MeasureSpec.getSize(h));
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        update();
    }
    @Override protected void onDetachedFromWindow() {
        attached = false;
        visible.remove(this);
        if (visible.isEmpty()) main.removeCallbacks(refresh);
        super.onDetachedFromWindow();
    }
    @Override protected void onVisibilityChanged(View v, int visibility) {
        super.onVisibilityChanged(v, visibility);
        if (attached) update();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (attached) update();
    }
    private void update() {
        if (!isShown() || getWindowVisibility() != VISIBLE || !matches(UtyaMarket.PACK, theme)) {
            visible.remove(this);
        } else if (visible.add(this)) {
            refreshVisible();
        }
        UtyaMarket.Quote q = quote();
        setContentDescription(q == null ? "$UTYA" : "$UTYA " + q.price + " " + q.change);
        invalidate();
    }
    private UtyaMarket.Quote quote() {
        return SystemClock.elapsedRealtime() - lastPrice < 90000 ? current : null;
    }
    private void label(Canvas canvas, String text, float x, float y, int size, int color, boolean right) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(dp(size));
        paint.setTypeface(size >= 15 ? AndroidUtilities.bold() : null);
        paint.setColor(Theme.getColor(color, theme));
        paint.setTextAlign(right ? Paint.Align.RIGHT : Paint.Align.LEFT);
        canvas.drawText(text, x, y, paint);
    }
    @Override protected void onDraw(Canvas canvas) {
        if (!matches(UtyaMarket.PACK, theme)) return;
        UtyaMarket.Quote q = quote();
        String price = q == null ? "—" : q.price;
        int accent = q != null && q.down ? Theme.key_text_RedRegular : Theme.key_dialogTextBlue;
        if (compact) {
            label(canvas, "$UTYA  " + price, 0, dp(18), 13, Theme.key_dialogTextBlack, false);
            if (q != null && getWidth() > dp(206))
                label(canvas, q.change, getWidth(), dp(18), 12, accent, true);
            return;
        }
        int left = dp(18), right = getWidth() - left;
        label(canvas, "$UTYA", left, dp(24), 16, Theme.key_dialogTextBlack, false);
        label(canvas, "TON", left, dp(44), 13, Theme.key_dialogTextGray2, false);
        label(canvas, price, right, dp(24), 16, Theme.key_dialogTextBlack, true);
        label(canvas, q == null ? "—" : q.change, right, dp(44), 13, accent, true);
        if (history == null || SystemClock.elapsedRealtime() - lastChart > 900000) return;
        float x0 = detail ? left : dp(92), x1 = detail ? right : right - dp(104);
        if (x1 - x0 < dp(30)) return;
        double low = history[0], high = low;
        for (double v : history) { low = Math.min(low, v); high = Math.max(high, v); }
        if (detail) {
            label(canvas, String.format(Locale.US, "$%.5f", high), left, dp(72), 12, Theme.key_dialogTextGray2, false);
            label(canvas, String.format(Locale.US, "$%.5f", low), left, dp(238), 12, Theme.key_dialogTextGray2, false);
            label(canvas, "24h · 1h", right, dp(238), 12, Theme.key_dialogTextGray2, true);
        }
        path.reset();
        for (int i = 0; i < history.length; i++) {
            float x = x0 + (x1 - x0) * i / (history.length - 1);
            double f = high == low ? 0.5 : (high - history[i]) / (high - low);
            float y = dp(detail ? 84 : 12) + (float) f * dp(detail ? 132 : 34);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.5f));
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Theme.getColor(accent, theme));
        canvas.drawPath(path, paint);
    }
}
