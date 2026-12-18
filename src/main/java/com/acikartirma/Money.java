package com.acikartirma;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Para yazma ve gösterme: 1k, 1.5m, 2b gibi. */
public final class Money {
    private static final Pattern P = Pattern.compile("^(\\d+(?:\\.\\d+)?)([kmbKMB])?$");
    private static final Pattern THOUSANDS = Pattern.compile("^\\d{1,3}(,\\d{3})+(\\.\\d+)?$");

    private Money() {}

    /** Geçersizse -1 döner. */
    public static long parse(String s) {
        if (s == null) return -1;
        s = s.trim().replace("$", "").replace(" ", "");
        if (THOUSANDS.matcher(s).matches()) s = s.replace(",", "");
        else s = s.replace(',', '.');
        Matcher m = P.matcher(s);
        if (!m.matches()) return -1;
        double v = Double.parseDouble(m.group(1));
        double mult = 1;
        String suf = m.group(2);
        if (suf != null) {
            switch (Character.toLowerCase(suf.charAt(0))) {
                case 'k' -> mult = 1e3;
                case 'm' -> mult = 1e6;
                case 'b' -> mult = 1e9;
                default -> { }
            }
        }
        return Math.round(v * mult);
    }

    public static String format(long n) {
        if (n <= 0) return "$0";
        if (n >= 1_000_000_000L) return f(n / 1e9, "B");
        if (n >= 1_000_000L) return f(n / 1e6, "M");
        if (n >= 1_000L) return f(n / 1e3, "K");
        return "$" + n;
    }

    private static String f(double v, String suffix) {
        String t = String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
        return "$" + t + suffix;
    }
}
