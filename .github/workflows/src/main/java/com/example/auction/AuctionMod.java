package com.example.auction;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

public class AuctionMod implements ClientModInitializer {
    public static final AuctionState STATE = new AuctionState();
    /** Set false if you don't want the mod to post to public chat. */
    public static boolean ANNOUNCE_IN_CHAT = true;

    private static KeyMapping openKey;
    private static int fireworkTicks = 0;
    private static final RandomSource RNG = RandomSource.create();

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("donutauction", "main"));
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.donutauction.open", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, category));

        // Listen for "X paid you $Y"
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) STATE.handleChat(message.getString());
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;
            while (openKey.consumeClick()) {
                mc.gui.setScreen(new AuctionScreen());
            }
            if (STATE.active && STATE.secondsLeft() <= 0) endAuction(mc);
            if (fireworkTicks > 0) {
                spawnFireworks(mc);
                fireworkTicks--;
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("donutauction", "hud"), AuctionMod::extractHud);
    }

    private static void endAuction(Minecraft mc) {
        STATE.active = false;
        List<Map.Entry<String, Double>> lb = STATE.leaderboard();
        if (lb.isEmpty()) {
            mc.player.displayClientMessage(Component.literal("[Auction] Ended with no valid bids."), false);
            return;
        }
        STATE.winner = lb.get(0).getKey();
        STATE.winnerAmount = lb.get(0).getValue();
        STATE.winnerShowUntilMs = System.currentTimeMillis() + 10_000;
        fireworkTicks = 20 * 8; // 8 seconds of fireworks
        if (ANNOUNCE_IN_CHAT) {
            mc.player.connection.sendChat("Auction over! " + STATE.winner + " wins "
                    + STATE.itemName + " with " + AuctionState.format(STATE.winnerAmount) + "!");
        }
    }

    private static void spawnFireworks(Minecraft mc) {
        var p = mc.player;
        if (fireworkTicks % 6 == 0) {
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
                    SoundSource.AMBIENT, 1f, 1f, false);
        }
        for (int i = 0; i < 12; i++) {
            double x = p.getX() + (RNG.nextDouble() - 0.5) * 6;
            double y = p.getEyeY() + 1 + RNG.nextDouble() * 3;
            double z = p.getZ() + (RNG.nextDouble() - 0.5) * 6;
            double vx = (RNG.nextDouble() - 0.5) * 0.6;
            double vy = (RNG.nextDouble() - 0.2) * 0.6;
            double vz = (RNG.nextDouble() - 0.5) * 0.6;
            mc.level.addParticle(ParticleTypes.FIREWORK, x, y, z, vx, vy, vz);
        }
    }

    /** Flip-style spin: the GUI can't do true 3D rotation, so we squash the item horizontally with a cosine. */
    private static void spinningItem(GuiGraphicsExtractor g, ItemStack stack, float cx, float cy, float size) {
        float angle = (System.currentTimeMillis() % 2400L) / 2400f * (float) (Math.PI * 2);
        float sx = (float) Math.cos(angle);
        if (Math.abs(sx) < 0.08f) sx = sx < 0 ? -0.08f : 0.08f;
        float scale = size / 16f;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale * sx, scale);
        g.item(stack, -8, -8);
        g.pose().popMatrix();
    }

    private static void centered(GuiGraphicsExtractor g, Font font, String text, int cx, int y, int color) {
        g.text(font, text, cx - font.width(text) / 2, y, color, true);
    }

    private static void extractHud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int cx = mc.getWindow().getGuiScaledWidth() / 2;

        if (STATE.active) {
            List<Map.Entry<String, Double>> lb = STATE.leaderboard();
            long s = STATE.secondsLeft();
            String lead = lb.isEmpty()
                    ? "No bids yet - min " + AuctionState.format(STATE.minimum)
                    : "Leading: " + lb.get(0).getKey() + " - " + AuctionState.format(lb.get(0).getValue());
            centered(g, font, lead, cx, 10, 0xFFFFD700);
            centered(g, font, String.format("Ends in %d:%02d", s / 60, s % 60), cx, 22, 0xFFFFFFFF);
            spinningItem(g, STATE.stack, cx, 70, 64);
            centered(g, font, STATE.itemName, cx, 106, 0xFFFFFFFF);
            for (int i = 1; i < Math.min(3, lb.size()); i++) {
                centered(g, font, (i + 1) + ". " + lb.get(i).getKey() + " - "
                        + AuctionState.format(lb.get(i).getValue()), cx, 106 + i * 11, 0xFFAAAAAA);
            }
        }

        if (STATE.winner != null && System.currentTimeMillis() < STATE.winnerShowUntilMs) {
            String title = STATE.winner + " WINS!";
            g.pose().pushMatrix();
            g.pose().translate(cx, 20f);
            g.pose().scale(3f, 3f);
            g.text(font, title, -font.width(title) / 2, 0, 0xFFFFD700, true);
            g.pose().popMatrix();
            spinningItem(g, STATE.stack, cx, 90, 64);
            centered(g, font, STATE.itemName + " - " + AuctionState.format(STATE.winnerAmount), cx, 126, 0xFFFFFFFF);
        }
    }
}
