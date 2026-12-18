package com.acikartirma;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.List;

/** Ekranın sağ üstündeki açık artırma paneli. Yayında görünen kısım budur. */
public final class AuctionHud {
    static final int W = 200;
    static final int H = 168;
    private static final long SLIDE_MS = 450;

    private AuctionHud() {}

    /** Tema renkleri. Yazı değil, yalnızca renk ve süs değişir. */
    record Palette(int top, int bottom, int border, int accent, int header, int stripe) {}

    static Palette palette(Auction.Theme t) {
        return switch (t) {
            case YILBASI -> new Palette(0xF0143527, 0xF00A1F17, 0xFFFF4D5A, 0xFFFFD36B, 0xFFB3202D, 0xFF2E8B57);
            case HALLOWEEN -> new Palette(0xF0241333, 0xF00D0712, 0xFFFF7A1A, 0xFFB86BFF, 0xFF5B2A8C, 0xFFFF7A1A);
            default -> new Palette(0xF0161B26, 0xF00E1118, 0xFFFFB020, 0xFFFFD778, 0xFFC98200, 0xFFFFE08A);
        };
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        if (!Auction.hudVisible()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;

        long now = System.currentTimeMillis();
        int x = ctx.getScaledWindowWidth() - W - 6 + slide(now);
        int y = 6;
        Palette p = palette(Auction.theme);
        boolean ended = Auction.status == Auction.Status.ENDED;
        Auction.Bid top = Auction.top();

        // Çerçeve rengi: Halloween'de nefes alır, satışta altın gibi yanıp söner.
        int border = p.border();
        if (Auction.theme == Auction.Theme.HALLOWEEN) {
            border = lerp(0xFFFF7A1A, 0xFFB86BFF, (Math.sin(now / 400.0) + 1) / 2);
        }
        if (ended && top != null) {
            border = lerp(0xFFFFD700, 0xFFFFFFFF, (Math.sin(now / 120.0) + 1) / 2);
        }

        panel(ctx, x, y, W, H, p.top(), p.bottom(), border);
        effects(ctx, x, y, now);

        // Başlık şeridi. Tema adı yazılmaz, yalnızca renkler ve küçük simge değişir.
        ctx.fill(x + 1, y + 1, x + W - 1, y + 17, p.header());
        ctx.fill(x + 1, y + 17, x + W - 1, y + 18, p.stripe());
        icon(ctx, Auction.theme, x + 7, y + 4);
        String title = "AÇIK ARTIRMA";
        int titleColor = 0xFFFFFFFF;
        if (ended) {
            title = top == null ? "TEKLİF GELMEDİ" : "SATILDI!";
            titleColor = 0xFFFFE066;
        }
        ctx.drawTextWithShadow(tr, title, x + 22, y + 5, titleColor);

        // Eşya kutusu ve ikon (2 kat büyük).
        ctx.fill(x + 8, y + 22, x + 50, y + 64, 0xFF0B0E14);
        ctx.fill(x + 8, y + 22, x + 50, y + 23, p.border());
        ctx.fill(x + 8, y + 63, x + 50, y + 64, p.border());
        ctx.fill(x + 8, y + 22, x + 9, y + 64, p.border());
        ctx.fill(x + 49, y + 22, x + 50, y + 64, p.border());
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x + 13, y + 27);
        m.scale(2f, 2f);
        ctx.drawItem(Auction.stack, 0, 0);
        m.popMatrix();

        int tx = x + 57;
        ctx.drawTextWithShadow(tr, tr.trimToWidth(Auction.itemName(), W - 65), tx, y + 24, 0xFFFFFFFF);
        ctx.drawTextWithShadow(tr, "Min " + Money.format(Auction.min) + "   Worth "
                + (Auction.worth > 0 ? Money.format(Auction.worth) : "-"), tx, y + 35, 0xFFA9B2C6);

        // Geri sayım ve ilerleme çubuğu.
        long ms = Auction.remainingMs();
        long s = (ms + 999) / 1000;
        boolean urgent = Auction.status == Auction.Status.RUNNING && s <= 10;
        int timeColor = urgent && (now / 400) % 2 == 0 ? 0xFFFF6B6B : 0xFFFFFFFF;
        scaled(ctx, tr, (s / 60) + ":" + String.format("%02d", s % 60), tx, y + 47, 2f, timeColor);

        double frac = ended ? 0 : Math.min(1.0, ms / (double) (Auction.durationSec * 1000));
        int barW = W - 16;
        ctx.fill(x + 8, y + 67, x + 8 + barW, y + 70, 0x55FFFFFF);
        ctx.fill(x + 8, y + 67, x + 8 + (int) (barW * frac), y + 70, urgent ? 0xFFFF6B6B : p.accent());

        // En yüksek teklif kartı. Yeni teklif gelince kısa süre parlar.
        double flash = top == null ? 0 : Math.max(0, 1 - (now - Auction.lastBidAt) / 700.0);
        int cardColor = ((0x30 + (int) (flash * 0x70)) << 24) | (p.accent() & 0xFFFFFF);
        ctx.fill(x + 8, y + 74, x + W - 8, y + 120, cardColor);
        ctx.fill(x + 8, y + 74, x + 10, y + 120, p.accent());
        ctx.drawTextWithShadow(tr, ended ? "KAZANAN" : "EN YÜKSEK TEKLİF", x + 15, y + 79, 0xFFA9B2C6);
        if (top == null) {
            ctx.drawTextWithShadow(tr, "Henüz teklif yok", x + 15, y + 97, 0xFFFFFFFF);
        } else {
            scaled(ctx, tr, Money.format(top.amount()), x + 15, y + 89, 2f, p.accent());
            ctx.drawTextWithShadow(tr, tr.trimToWidth(top.name(), 100), x + 15, y + 108, 0xFFFFFFFF);
            if (Auction.worth > 0) {
                long pct = Math.round(top.amount() * 100.0 / Auction.worth);
                String ps = "Worth'ün %" + pct;
                ctx.drawTextWithShadow(tr, ps, x + W - 12 - tr.getWidth(ps), y + 108, pct >= 100 ? 0xFF4FD18B : 0xFFA9B2C6);
            }
        }

        // Worth çubuğu: teklifin worth'e ne kadar yaklaştığını gösterir.
        if (Auction.worth > 0) {
            double wf = top == null ? 0 : Math.min(1.0, top.amount() / (double) Auction.worth);
            ctx.fill(x + 8, y + 124, x + 8 + barW, y + 127, 0x55FFFFFF);
            ctx.fill(x + 8, y + 124, x + 8 + (int) (barW * wf), y + 127, wf >= 1.0 ? 0xFF4FD18B : p.border());
        }

        // Önceki teklifler.
        List<Auction.Bid> bids = Auction.bids;
        for (int k = 0; k < 3; k++) {
            int i = bids.size() - 2 - k;
            if (i < 0) break;
            Auction.Bid b = bids.get(i);
            int ly = y + 133 + k * 11;
            ctx.drawTextWithShadow(tr, "#" + (k + 2), x + 10, ly, 0xFF7C869B);
            ctx.drawTextWithShadow(tr, tr.trimToWidth(b.name(), 100), x + 28, ly, 0xFFD5DAE6);
            String a = Money.format(b.amount());
            ctx.drawTextWithShadow(tr, a, x + W - 10 - tr.getWidth(a), ly, p.accent());
        }
    }

    /** Panelin sağdan kayarak girmesi ve bitince kayarak çıkması. */
    private static int slide(long now) {
        double in = Math.min(1.0, (now - Auction.startedAt) / (double) SLIDE_MS);
        double off = Math.pow(1 - in, 3);
        if (Auction.status == Auction.Status.ENDED) {
            double t = (now - Auction.endedAt - (Auction.HIDE_DELAY_MS - SLIDE_MS)) / (double) SLIDE_MS;
            t = Math.max(0, Math.min(1, t));
            off = Math.max(off, t * t * t);
        }
        return (int) Math.round(off * (W + 12));
    }

    /** Köşeleri hafif kesik, dikey geçişli panel. */
    static void panel(DrawContext ctx, int x, int y, int w, int h, int top, int bottom, int border) {
        ctx.fillGradient(x + 1, y, x + w - 1, y + h, top, bottom);
        ctx.fillGradient(x, y + 1, x + w, y + h - 1, top, bottom);
        ctx.fill(x + 1, y, x + w - 1, y + 1, border);
        ctx.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        ctx.fill(x, y + 1, x + 1, y + h - 1, border);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
    }

    /** Temaya göre arka plan süsü: kar, kıvılcım. */
    private static void effects(DrawContext ctx, int x, int y, long now) {
        if (Auction.theme == Auction.Theme.YILBASI) {
            for (int i = 0; i < 30; i++) {
                int sx = x + 2 + (i * 53 + (int) (Math.sin(now / 900.0 + i) * 3)) % (W - 4);
                int sy = y + 19 + (int) ((now / 35 + i * 19) % (H - 21));
                ctx.fill(sx, sy, sx + 1, sy + 1, 0xCCFFFFFF);
            }
        } else if (Auction.theme == Auction.Theme.HALLOWEEN) {
            for (int i = 0; i < 14; i++) {
                int sx = x + 4 + (i * 71 + (int) (Math.sin(now / 700.0 + i) * 4)) % (W - 8);
                int sy = y + H - 2 - (int) ((now / 45 + i * 23) % (H - 21));
                ctx.fill(sx, sy, sx + 1, sy + 1, i % 2 == 0 ? 0xAAFF7A1A : 0xAAB86BFF);
            }
        }
    }

    /** Başlıktaki küçük simge (9x9). Normal: altın para, Yılbaşı: çam, Halloween: balkabağı. */
    static void icon(DrawContext ctx, Auction.Theme t, int x, int y) {
        switch (t) {
            case YILBASI -> {
                ctx.fill(x + 4, y, x + 5, y + 1, 0xFFFFE066);
                ctx.fill(x + 3, y + 1, x + 6, y + 3, 0xFF3DBE6B);
                ctx.fill(x + 2, y + 3, x + 7, y + 5, 0xFF3DBE6B);
                ctx.fill(x + 1, y + 5, x + 8, y + 7, 0xFF2E9E58);
                ctx.fill(x + 4, y + 7, x + 5, y + 9, 0xFF7A4B24);
            }
            case HALLOWEEN -> {
                ctx.fill(x + 4, y, x + 5, y + 2, 0xFF3DBE6B);
                ctx.fill(x + 1, y + 2, x + 8, y + 8, 0xFFFF8A1F);
                ctx.fill(x, y + 3, x + 9, y + 7, 0xFFFF8A1F);
                ctx.fill(x + 2, y + 4, x + 3, y + 5, 0xFF2A1200);
                ctx.fill(x + 6, y + 4, x + 7, y + 5, 0xFF2A1200);
                ctx.fill(x + 3, y + 6, x + 6, y + 7, 0xFF2A1200);
            }
            default -> {
                ctx.fill(x + 2, y, x + 7, y + 9, 0xFFFFD23F);
                ctx.fill(x, y + 2, x + 9, y + 7, 0xFFFFD23F);
                ctx.fill(x + 4, y + 2, x + 5, y + 7, 0xFFB87800);
            }
        }
    }

    private static void scaled(DrawContext ctx, TextRenderer tr, String s, int x, int y, float k, int color) {
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(k, k);
        ctx.drawTextWithShadow(tr, s, 0, 0, color);
        m.popMatrix();
    }

    private static int lerp(int a, int b, double k) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - k) + ((b >> 16) & 0xFF) * k);
        int g = (int) (((a >> 8) & 0xFF) * (1 - k) + ((b >> 8) & 0xFF) * k);
        int bl = (int) ((a & 0xFF) * (1 - k) + (b & 0xFF) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
