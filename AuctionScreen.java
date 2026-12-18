package com.acikartirma;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

/** Ayar menüsü: eşya, süre, minimum, worth, tema, başlat. */
public class AuctionScreen extends Screen {
    private TextFieldWidget item, dur, min, worth;
    private ButtonWidget themeBtn, snipeBtn;
    private String error = "";

    public AuctionScreen() {
        super(Text.literal("Açık artırma"));
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int left = cx - 100;
        int y = height / 2 - 86;

        item = new TextFieldWidget(textRenderer, left, y, 150, 20, Text.literal("Eşya"));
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
        }).dimensions(left + 154, y, 46, 20).build());

        y += 34;
        dur = new TextFieldWidget(textRenderer, left, y, 96, 20, Text.literal("Süre"));
        dur.setMaxLength(6);
        dur.setText(String.valueOf(Auction.durationSec));
        addDrawableChild(dur);
        snipeBtn = ButtonWidget.builder(Text.empty(), b -> {
            Auction.antiSnipe = !Auction.antiSnipe;
            refreshLabels();
        }).dimensions(left + 100, y, 100, 20).build();
        addDrawableChild(snipeBtn);

        y += 34;
        min = new TextFieldWidget(textRenderer, left, y, 96, 20, Text.literal("Minimum"));
        min.setMaxLength(16);
        min.setText(Money.format(Auction.min).replace("$", "").toLowerCase(Locale.ROOT));
        addDrawableChild(min);
        worth = new TextFieldWidget(textRenderer, left + 104, y, 96, 20, Text.literal("Worth"));
        worth.setMaxLength(16);
        worth.setPlaceholder(Text.literal("500k"));
        if (Auction.worth > 0) worth.setText(Money.format(Auction.worth).replace("$", "").toLowerCase(Locale.ROOT));
        addDrawableChild(worth);

        y += 30;
        themeBtn = ButtonWidget.builder(Text.empty(), b -> {
            Auction.theme = Auction.theme.next();
            refreshLabels();
        }).dimensions(left, y, 200, 20).build();
        addDrawableChild(themeBtn);

        y += 30;
        addDrawableChild(ButtonWidget.builder(Text.literal("Başlat"), b -> {
            error = apply();
            if (error.isEmpty()) {
                Auction.start();
                close();
            }
        }).dimensions(left, y, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Bitir"), b -> {
            Auction.end();
            close();
        }).dimensions(left + 102, y, 98, 20).build());

        refreshLabels();
    }

    private void refreshLabels() {
        themeBtn.setMessage(Text.literal("Tema: " + Auction.theme.label));
        snipeBtn.setMessage(Text.literal("Süre uzatma: " + (Auction.antiSnipe ? "Açık" : "Kapalı")));
    }

    /** Alanları okur. Hata varsa mesajı, yoksa boş metin döner. */
    private String apply() {
        String raw = item.getText().trim().toLowerCase(Locale.ROOT);
        Identifier id = Identifier.tryParse(raw.contains(":") ? raw : "minecraft:" + raw);
        if (id == null || !Registries.ITEM.containsId(id)) return "Bilinmeyen eşya: " + raw;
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

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int left = width / 2 - 100;
        int y = height / 2 - 86;
        ctx.drawCenteredTextWithShadow(textRenderer, "Açık artırma", width / 2, y - 22, 0xFFFFD778);
        ctx.drawTextWithShadow(textRenderer, "Eşya (id)", left, y - 10, 0xFFB0B8C8);
        ctx.drawTextWithShadow(textRenderer, "Süre (saniye)", left, y + 24, 0xFFB0B8C8);
        ctx.drawTextWithShadow(textRenderer, "Minimum", left, y + 58, 0xFFB0B8C8);
        ctx.drawTextWithShadow(textRenderer, "Worth", left + 104, y + 58, 0xFFB0B8C8);
        if (!error.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, error, width / 2, y + 156, 0xFFFF6B6B);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
