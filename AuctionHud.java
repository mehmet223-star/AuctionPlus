package com.acikartirma;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.List;

/** Ekranın sağ üstündeki açık artırma paneli. Yayında görünen kısım budur. */
public final class AuctionHud {
    private AuctionHud() {}

    private record Palette(int top, int bottom, int border, int accent) {}

    private static Palette palette(Auction.Theme t) {
        return switch (t) {
            case YILBASI -> new Palette(0xE0143527, 0xE00A1F17, 0xFFFF4D5A, 0xFFFFD36B);
            case HALLOWEEN -> new Palette(0xE0241333, 0xE00D0712, 0xFFFF7A1A, 0xFFB86BFF);
            default -> new Palette(0xE0161B26, 0xE00E1118, 0xFFFFB020, 0xFFFFD778);
        };
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        if (Auction.status == Auction.Status.IDLE) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;

        final int w = 190, h = 156;
        int x = ctx.getScaledWindowWidth() - w - 6;
        int y = 6;
        Palette p = palette(Auction.theme);
        long now = System.currentTimeMillis();

        ctx.fillGradient(x, y, x + w, y + h, p.top(), p.bottom());

        int border = p.border();
        if (Auction.theme == Auction.Theme.HALLOWEEN) {
            // Turuncu ile mor arasında yavaşça yanıp söner.
            double k = (Math.sin(now / 400.0) + 1) / 2;
            border = lerp(0xFFFF7A1A, 0xFFB86BFF, k);
        }
        ctx.drawBorder(x, y, w, h, border);

        if (Auction.theme == Auction.Theme.YILBASI) {
            for (int i = 0; i < 28; i++) {
                int sx = x + 2 + (i * 53 + (int) (Math.sin(now / 900.0 + i) * 3)) % (w - 4);
                int sy = y + 2 + (int) ((now / 35 + i * 19) % (h - 4));
                ctx.fill(sx, sy, sx + 1, sy + 1, 0xCCFFFFFF);
            }
        }

        boolean ended = Auction.status == Auction.Status.ENDED;
        Auction.Bid top = Auction.top();

        String title = Auction.theme == Auction.Theme.YILBASI ? "YILBAŞI AÇIK ARTIRMA"
                : Auction.theme == Auction.Theme.HALLOWEEN ? "CADI AÇIK ARTIRMA" : "AÇIK ARTIRMA";
        if (ended) title = top == null ? "TEKLİF GELMEDİ" : "SATILDI!";
        ctx.drawCenteredTextWithShadow(tr, title, x + w / 2, y + 5, p.accent());

        // Eşya ikonu, iki kat büyük.
        var m = ctx.getMatrices();
        m.push();
        m.translate(x + 8, y + 18, 0);
        m.scale(2f, 2f, 1f);
        ctx.drawItem(Auction.stack, 0, 0);
        m.pop();

        int tx = x + 46;
        ctx.drawTextWithShadow(tr, tr.trimToWidth(Auction.itemName(), w - 52), tx, y + 19, 0xFFFFFFFF);
        ctx.drawTextWithShadow(tr, "Min " + Money.format(Auction.min), tx, y + 31, 0xFFB0B8C8);
        ctx.drawTextWithShadow(tr, "Worth " + (Auction.worth > 0 ? Money.format(Auction.worth) : "-"), tx, y + 41, 0xFFB0B8C8);

        // Geri sayım.
        long ms = Auction.remainingMs();
        long s = (ms + 999) / 1000;
        String time = (s / 60) + ":" + String.format("%02d", s % 60);
        int timeColor = (Auction.status == Auction.Status.RUNNING && s <= 10 && (now / 400) % 2 == 0) ? 0xFFFF6B6B : 0xFFFFFFFF;
        m.push();
        m.translate(x + 8, y + 54, 0);
        m.scale(2f, 2f, 1f);
        ctx.drawTextWithShadow(tr, time, 0, 0, timeColor);
        m.pop();

        // En yüksek teklif.
        ctx.fill(x + 6, y + 72, x + w - 6, y + 73, p.border());
        ctx.drawTextWithShadow(tr, ended ? "Kazanan" : "En yüksek teklif", x + 8, y + 77, 0xFFB0B8C8);
        if (top == null) {
            ctx.drawTextWithShadow(tr, "Henüz teklif yok", x + 8, y + 88, 0xFFFFFFFF);
        } else {
            m.push();
            m.translate(x + 8, y + 87, 0);
            m.scale(1.5f, 1.5f, 1f);
            ctx.drawTextWithShadow(tr, Money.format(top.amount()), 0, 0, p.accent());
            m.pop();
            ctx.drawTextWithShadow(tr, tr.trimToWidth(top.name(), w - 70), x + 8, y + 102, 0xFFFFFFFF);
            if (Auction.worth > 0) {
                long pct = Math.round(top.amount() * 100.0 / Auction.worth);
                String ps = "Worth'ün %" + pct;
                ctx.drawTextWithShadow(tr, ps, x + w - 8 - tr.getWidth(ps), y + 102, pct >= 100 ? 0xFF4FD18B : 0xFFB0B8C8);
            }
        }

        // Önceki teklifler.
        List<Auction.Bid> bids = Auction.bids;
        int shown = 0;
        for (int i = bids.size() - 2; i >= 0 && shown < 3; i--, shown++) {
            Auction.Bid b = bids.get(i);
            int ly = y + 116 + shown * 11;
            ctx.drawTextWithShadow(tr, tr.trimToWidth(b.name(), 100), x + 8, ly, 0xFFD5DAE6);
            String a = Money.format(b.amount());
            ctx.drawTextWithShadow(tr, a, x + w - 8 - tr.getWidth(a), ly, p.accent());
        }
    }

    private static int lerp(int a, int b, double k) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - k) + ((b >> 16) & 0xFF) * k);
        int g = (int) (((a >> 8) & 0xFF) * (1 - k) + ((b >> 8) & 0xFF) * k);
        int bl = (int) ((a & 0xFF) * (1 - k) + (b & 0xFF) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
