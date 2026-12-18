package com.acikartirma;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class AuctionMod implements ClientModInitializer {
    private static KeyBinding openKey;

    /**
     * Sohbetten teklif yakalama. Şu biçimleri okur:
     *   Steve: 1.5m      <Steve> 1.5m      [VIP] Steve » bid 2m
     * Sunucunun sohbet biçimi farklıysa bu satırı değiştir.
     */
    private static final Pattern CHAT_BID = Pattern.compile(
            "^(?:\\[[^\\]]*\\]\\s*)*<?(\\w{3,16})>?\\s*[»:>›]\\s*(?:bid\\s+)?\\$?(\\d[\\d.,]*\\s*[kKmMbB]?)\\s*$",
            Pattern.CASE_INSENSITIVE);

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("acikartirma", "main"));
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.acikartirma.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Auction.tick();
            while (openKey.wasPressed()) client.setScreen(new AuctionScreen());
        });

        HudElementRegistry.attachElementAfter(VanillaHudElements.SUBTITLES,
                Identifier.of("acikartirma", "panel"), AuctionHud::render);

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChat(message.getString());
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> onChat(message.getString()));

        ClientCommandRegistrationCallback.EVENT.register(AuctionMod::commands);
    }

    private static void onChat(String text) {
        if (Auction.status != Auction.Status.RUNNING) return;
        Matcher m = CHAT_BID.matcher(text.trim());
        if (!m.matches()) return;
        long amount = Money.parse(m.group(2));
        if (amount <= 0) return;
        String name = m.group(1);
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            if (Auction.bid(name, amount) == null) {
                Auction.say("Teklif: " + name + " " + Money.format(amount));
            }
        });
    }

    private static void commands(CommandDispatcher<FabricClientCommandSource> d, CommandRegistryAccess reg) {
        d.register(literal("acik")
                .executes(c -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    mc.send(() -> mc.setScreen(new AuctionScreen()));
                    return 1;
                })
                .then(literal("start").executes(c -> {
                    Auction.start();
                    reply(c.getSource(), "Başladı: " + Auction.itemName());
                    return 1;
                }))
                .then(literal("end").executes(c -> {
                    Auction.end();
                    return 1;
                }))
                .then(literal("reset").executes(c -> {
                    Auction.reset();
                    reply(c.getSource(), "Sıfırlandı.");
                    return 1;
                }))
                .then(literal("duyur").executes(c -> {
                    announce();
                    return 1;
                }))
                .then(literal("esya").executes(c -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc.player == null || mc.player.getMainHandStack().isEmpty()) {
                        reply(c.getSource(), "Elinde eşya yok.");
                        return 0;
                    }
                    ItemStack held = mc.player.getMainHandStack().copy();
                    held.setCount(1);
                    Auction.stack = held;
                    reply(c.getSource(), "Eşya: " + Auction.itemName());
                    return 1;
                }))
                .then(literal("min").then(argument("miktar", StringArgumentType.word()).executes(c -> {
                    long v = Money.parse(StringArgumentType.getString(c, "miktar"));
                    if (v < 0) { reply(c.getSource(), "Geçersiz miktar."); return 0; }
                    Auction.min = v;
                    reply(c.getSource(), "Minimum " + Money.format(v));
                    return 1;
                })))
                .then(literal("worth").then(argument("miktar", StringArgumentType.word()).executes(c -> {
                    long v = Money.parse(StringArgumentType.getString(c, "miktar"));
                    if (v < 0) { reply(c.getSource(), "Geçersiz miktar."); return 0; }
                    Auction.worth = v;
                    reply(c.getSource(), "Worth " + Money.format(v));
                    return 1;
                })))
                .then(literal("sure").then(argument("saniye", IntegerArgumentType.integer(5)).executes(c -> {
                    Auction.durationSec = IntegerArgumentType.getInteger(c, "saniye");
                    reply(c.getSource(), "Süre " + Auction.durationSec + " saniye");
                    return 1;
                })))
                .then(literal("tema").then(argument("ad", StringArgumentType.word()).executes(c -> {
                    Auction.theme = Auction.Theme.byName(StringArgumentType.getString(c, "ad"));
                    reply(c.getSource(), "Tema: " + Auction.theme.label);
                    return 1;
                })))
                .then(literal("bid")
                        .then(argument("isim", StringArgumentType.word())
                                .then(argument("miktar", StringArgumentType.word()).executes(c -> {
                                    long v = Money.parse(StringArgumentType.getString(c, "miktar"));
                                    if (v <= 0) { reply(c.getSource(), "Geçersiz miktar."); return 0; }
                                    String err = Auction.bid(StringArgumentType.getString(c, "isim"), v);
                                    reply(c.getSource(), err == null ? "Teklif eklendi." : err);
                                    return err == null ? 1 : 0;
                                }))))
                .then(literal("sil").executes(c -> {
                    if (!Auction.bids.isEmpty()) Auction.bids.remove(Auction.bids.size() - 1);
                    reply(c.getSource(), "Son teklif silindi.");
                    return 1;
                })));
    }

    /** Sonucu herkese görünen sohbete yazar. */
    private static void announce() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        Auction.Bid t = Auction.top();
        String msg = t == null
                ? Auction.itemName() + " için teklif gelmedi."
                : Auction.itemName() + " açık artırmasını " + t.name() + " " + Money.format(t.amount()) + " ile kazandı!";
        mc.player.networkHandler.sendChatMessage(msg);
    }

    private static void reply(FabricClientCommandSource src, String msg) {
        src.sendFeedback(Text.literal("§6[Açık artırma] §f" + msg));
    }
}
