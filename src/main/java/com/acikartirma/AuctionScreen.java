package com.acikartirma;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.Locale;

/** Ayar menüsü: eşya, süre, minimum, worth, tema, başlat. */
public class AuctionScreen extends Screen {
    private static final int PW = 232;
    private static final int PH = 208;

    private TextFieldWidget item, dur, min, worth;
    private ButtonWidget snipeBtn;
    private final ButtonWidget[] themeBtns = new ButtonWidget[3];
    private String error = "";

    public AuctionScreen() {
        super(Text.literal("Açık artırma"));
    }

    private int px() { return width / 2 - PW / 2; }
    private int py() { return height / 2 - PH / 2; }

    @Override
    protected void init() {
        int l = px() + 8;
        int t = py();

        item = new TextFieldWidget(textRenderer, l, t + 36, 160, 20, Text.literal("Eşya"));
        item.setMaxLength(64);
        item.setText(Registries.ITEM.getId(Auction.stack.getItem()).getPath());
        item.setPlaceholder(Text.literal("netherite_ingot"));
        addDrawableChild(item);
        addDrawableChild(ButtonWidget.builder(Text.literal("Elim"), b -> {
            if (client != null && client.player != null && !client.player.getMainHandStack().isEmpty()) {
                ItemStack held = client.player.getMainHandStack().copy();
                held.setCount(1);
                Auction.stack = held;
                item.setText(Registries.ITEM.getId(held.getItem()).getPath());
            }
        }).dimensions(l + 164, t + 36, 52, 20).build());

        dur = new TextFieldWidget(textRenderer, l, t + 72, 106, 20, Text.literal("Süre"));
        dur.setMaxLength(6);
        dur.setText(String.valueOf(Auction.durationSec));
        addDrawableChild(dur);
        snipeBtn = ButtonWidget.builder(Text.empty(), b -> {
            Auction.antiSnipe = !Auction.antiSnipe;
            refreshLabels();
        }).dimensions(l + 110, t + 72, 106, 20).build();
        addDrawableChild(snipeBtn);

        min = new TextFieldWidget(textRenderer, l, t + 108, 106, 20, Text.literal("Minimum"));
        min.setMaxLength(16);
        min.setText(Money.format(Auction.min).replace("$", "").toLowerCase(Locale.ROOT));
        addDrawableChild(min);
        worth = new TextFieldWidget(textRenderer, l + 110, t + 108, 106, 20, Text.literal("Worth"));
        worth.setMaxLength(16);
        worth.setPlaceholder(Text.literal("500k"));
        if (Auction.worth > 0) worth.setText(Money.format(Auction.worth).replace("$", "").toLowerCase(Locale.ROOT));
        addDrawableChild(worth);

        Auction.Theme[] themes = Auction.Theme.values();
        for (int i = 0; i < themes.length; i++) {
            final Auction.Theme th = themes[i];
            themeBtns[i] = ButtonWidget.builder(Text.empty(), b -> {
                Auction.theme = th;
                refreshLabels();
            }).dimensions(l + i * 73, t + 138, 70, 20).build();
            addDrawableChild(themeBtns[i]);
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Başlat").formatted(Formatting.GREEN, Formatting.BOLD), b -> {
            error = apply();
            if (error.isEmpty()) {
                Auction.start();
                close();
            }
        }).dimensions(l, t + 168, 106, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Bitir").formatted(Formatting.RED), b -> {
            Auction.end();
            close();
        }).dimensions(l + 110, t + 168, 106, 20).build());

        refreshLabels();
    }

    private void refreshLabels() {
        Auction.Theme[] themes = Auction.Theme.values();
        for (int i = 0; i < themes.length; i++) {
            boolean on = themes[i] == Auction.theme;
            themeBtns[i].setMessage(on
                    ? Text.literal(themes[i].label).formatted(Formatting.GOLD, Formatting.BOLD)
                    : Text.literal(themes[i].label).formatted(Formatting.GRAY));
        }
        snipeBtn.setMessage(Text.literal("Süre uzatma: " + (Auction.antiSnipe ? "Açık" : "Kapalı")));
    }

    /** Alanları okur. Hata varsa mesajı, yoksa boş metin döner. */
    private String apply() {
        Identifier id = parseItem();
        if (id == null) return "Bilinmeyen eşya: " + item.getText().trim();
        if (!Registries.ITEM.getId(Auction.stack.getItem()).equals(id)) {
            Auction.stack = new ItemStack(Registries.ITEM.get(id));
        }
        long d;
        try {
            d = Long.parseLong(dur.getText().trim());
        } catch (NumberFormatException e) {
            return "Süreyi saniye olarak yaz. Örnek: 60";
        }
        if (d < 5) return "Süre en az 5 saniye olmalı.";
        long mn = Money.parse(min.getText());
        if (mn < 0) return "Minimum parayı sayı olarak yaz. Örnek: 1k";
        long w = worth.getText().isBlank() ? 0 : Money.parse(worth.getText());
        if (w < 0) return "Worth değerini sayı olarak yaz. Örnek: 500k";
        Auction.durationSec = d;
        Auction.min = mn;
        Auction.worth = w;
        return "";
    }

    /** Alandaki yazıdan geçerli bir eşya kimliği çıkarır, yoksa null. */
    private Identifier parseItem() {
        String raw = item.getText().trim().toLowerCase(Locale.ROOT);
        if (raw.isEmpty()) return null;
        Identifier id = Identifier.tryParse(raw.contains(":") ? raw : "minecraft:" + raw);
        return id != null && Registries.ITEM.containsId(id) ? id : null;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        AuctionHud.Palette p = AuctionHud.palette(Auction.theme);
        int x = px(), y = py();
        AuctionHud.panel(ctx, x, y, PW, PH, p.top(), p.bottom(), p.border());
        ctx.fill(x + 1, y + 1, x + PW - 1, y + 21, p.header());
        ctx.fill(x + 1, y + 21, x + PW - 1, y + 22, p.stripe());
        AuctionHud.icon(ctx, Auction.theme, x + 8, y + 6);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int x = px(), y = py(), l = x + 8;
        ctx.drawTextWithShadow(textRenderer, "Açık artırma ayarları", x + 24, y + 7, 0xFFFFFFFF);

        // Yazdığın eşyanın küçük önizlemesi başlığın sağında.
        Identifier id = parseItem();
        if (id != null) ctx.drawItem(new ItemStack(Registries.ITEM.get(id)), x + PW - 22, y + 3);

        int gray = 0xFFA9B2C6;
        ctx.drawTextWithShadow(textRenderer, "Eşya", l, y + 26, gray);
        ctx.drawTextWithShadow(textRenderer, "Süre (saniye)", l, y + 62, gray);
        ctx.drawTextWithShadow(textRenderer, "Minimum", l, y + 98, gray);
        ctx.drawTextWithShadow(textRenderer, "Worth", l + 110, y + 98, gray);
        ctx.drawTextWithShadow(textRenderer, "Tema", l, y + 128, gray);
        if (!error.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, error, x + PW / 2, y + 193, 0xFFFF6B6B);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
