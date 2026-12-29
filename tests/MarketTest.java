package org.telegram.ui.Components;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

public final class MarketTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        check(UtyaMarket.matches(773947703670341644L, true));
        check(!UtyaMarket.matches(773947703670341644L, false));
        check(!UtyaMarket.matches(773947703670341645L, true));
        String pair = "{\"chainId\":\"ton\",\"baseToken\":{\"address\":\"" + UtyaMarket.TOKEN +
                "\"},\"pairAddress\":\"" + UtyaMarket.POOL +
                "\",\"priceUsd\":\"0.0123456\",\"priceChange\":{\"h24\":-2.125}}";
        String wrong = pair.replace(UtyaMarket.TOKEN, "UTYA");
        UtyaMarket.Quote q = UtyaMarket.quote("[" + wrong + "," + pair + "]");
        check(q.price.equals("$0.01235") && q.down && q.change.equals("-2.13% · 24h"));
        for (String invalid : new String[]{wrong, pair.replace("ton","eth"),
                pair.replace(UtyaMarket.POOL,"other"), pair.replace("0.0123456","-1")}) {
            try { UtyaMarket.quote("[" + invalid + "]"); throw new AssertionError(); }
            catch (IllegalArgumentException expected) { }
        }
        String chart = "{\"data\":{\"attributes\":{\"ohlcv_list\":[[2,0,0,0,2],[1,0,0,0,1],[3,0,0,0,-1],[2,0,0,0,3]]}}}";
        check(Arrays.equals(UtyaMarket.chart(chart), new double[]{1,3}));
        if (args.length == 2) {
            UtyaMarket.quote(Files.readString(Paths.get(args[0])));
            check(UtyaMarket.chart(Files.readString(Paths.get(args[1]))).length >= 2);
            System.out.println("Captured provider responses OK");
        }
        System.out.println("Market tests passed");
    }
}
