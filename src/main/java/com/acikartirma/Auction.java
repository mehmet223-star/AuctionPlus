package com.acikartirma;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Açık artırmanın tüm durumu. Tek bir artırma aynı anda çalışır. */
public final class Auction {
    public enum Status { IDLE, RUNNING, ENDED }

    public enum Theme {
        NORMAL("Normal"), YILBASI("Yılbaşı"), HALLOWEEN("Halloween");

        public final String label;

        Theme(String label) { this.label = label; }

        public Theme next() { return values()[(ordinal() + 1) % values().length]; }

        public static Theme byName(String s) {
            String x = s.toLowerCase();
            if (x.startsWith("yil") || x.startsWith("yıl") || x.startsWith("new") || x.startsWith("christ")) return YILBASI;
            if (x.startsWith("hal")) return HALLOWEEN;
            return NORMAL;
        }
    }

    public record Bid(String name, long amount) {}

    public static Status status = Status.IDLE;
    public static ItemStack stack = new ItemStack(Items.DIAMOND);
    public static long durationSec = 60;
    public static long min = 1000;
    public static long worth = 0;
    public static boolean antiSnipe = true;
    public static Theme theme = Theme.NORMAL;
    public static long endAt = 0;
    public static long startedAt = 0;
    public static long endedAt = 0;
    public static long lastBidAt = 0;
    /** Süre bitince panel bu kadar ms ekranda kalır, sonra kaybolur. */
    public static final long HIDE_DELAY_MS = 3000;
    public static final List<Bid> bids = new ArrayList<>();

    private Auction() {}

    public static Bid top() {
        return bids.isEmpty() ? null : bids.get(bids.size() - 1);
    }

    public static long remainingMs() {
        return switch (status) {
            case RUNNING -> Math.max(0, endAt - System.currentTimeMillis());
            case ENDED -> 0;
            default -> durationSec * 1000;
        };
    }

    public static String itemName() {
        return stack.getName().getString();
    }

    public static void start() {
        bids.clear();
        status = Status.RUNNING;
        startedAt = System.currentTimeMillis();
        endAt = startedAt + durationSec * 1000;
    }

    /** Panel ekranda görünmeli mi? Çalışırken evet, bittikten sonra 3 saniye. */
    public static boolean hudVisible() {
        if (status == Status.RUNNING) return true;
        return status == Status.ENDED && System.currentTimeMillis() - endedAt < HIDE_DELAY_MS;
    }

    public static void end() {
        if (status == Status.RUNNING) {
            status = Status.ENDED;
            endedAt = System.currentTimeMillis();
            Bid t = top();
            say(t == null ? "Süre bitti, teklif gelmedi." : "Süre bitti. Kazanan " + t.name() + ", " + Money.format(t.amount()));
        }
    }

    public static void reset() {
        status = Status.IDLE;
        bids.clear();
    }

    /** Teklifi ekler. Hata varsa mesajı, yoksa null döner. */
    public static String bid(String name, long amount) {
        if (status != Status.RUNNING) return "Açık artırma çalışmıyor.";
        if (amount < min) return "Teklif minimumun (" + Money.format(min) + ") altında.";
        Bid t = top();
        if (t != null && amount <= t.amount()) return "En yüksek teklif " + Money.format(t.amount()) + ", daha yükseğini yaz.";
        bids.add(new Bid(name, amount));
        lastBidAt = System.currentTimeMillis();
        if (antiSnipe && endAt - System.currentTimeMillis() < 10_000) {
            endAt = System.currentTimeMillis() + 10_000;
        }
        return null;
    }

    public static void tick() {
        if (status == Status.RUNNING && System.currentTimeMillis() >= endAt) end();
    }

    /** Sadece yayıncının göreceği sohbet mesajı. */
    public static void say(String msg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("§6[Açık artırma] §f" + msg), false);
        }
    }
}
