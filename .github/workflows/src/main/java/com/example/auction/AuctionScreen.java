package com.example.auction;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public class AuctionScreen extends Screen {
    private static final int ROW_H = 20;

    private record Entry(ItemStack stack, String name, String lower) {}

    private final List<Entry> all = new ArrayList<>();
    private List<Entry> filtered = new ArrayList<>();
    private Entry selected = null;
    private int scroll = 0;

    private EditBox search, duration, minimum;
    private int listX, listY, listW, listH;

    public AuctionScreen() {
        super(Component.literal("Donut Auction"));
        for (Item i : BuiltInRegistries.ITEM) {
            if (i == Items.AIR) continue;
            ItemStack st = new ItemStack(i);
            String n = st.getHoverName().getString();
            all.add(new Entry(st, n, n.toLowerCase()));
        }
        filtered = new ArrayList<>(all);
    }

    @Override
    protected void init() {
        listX = 20; listY = 50; listW = width / 2 - 30; listH = height - 80;

        search = new EditBox(font, listX, 24, listW, 18, Component.literal("Search"));
        search.setHint(Component.literal("Search items..."));
        search.setResponder(this::applyFilter);
        addRenderableWidget(search);

        int rx = width / 2 + 10, rw = width / 2 - 40;
        duration = new EditBox(font, rx, 90, rw, 18, Component.literal("Seconds"));
        duration.setValue("60");
        addRenderableWidget(duration);

        minimum = new EditBox(font, rx, 130, rw, 18, Component.literal("Minimum"));
        minimum.setValue("1000");
        addRenderableWidget(minimum);

        addRenderableWidget(Button.builder(Component.literal("Start Auction"), b -> start())
                .bounds(rx, 160, rw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel Current Auction"),
                b -> AuctionMod.STATE.cancel()).bounds(rx, 186, rw, 20).build());
    }

    private void applyFilter(String q) {
        String s = q.toLowerCase().trim();
        filtered = new ArrayList<>();
        for (Entry e : all) if (e.lower().contains(s)) filtered.add(e);
        scroll = 0;
    }

    private void start() {
        if (selected == null) return;
        int secs;
        try { secs = Integer.parseInt(duration.getValue().trim()); } catch (Exception e) { return; }
        double min = AuctionState.parseAmount(minimum.getValue());
        if (secs <= 0) return;
        AuctionMod.STATE.start(selected.stack(), secs, min);
        if (AuctionMod.ANNOUNCE_IN_CHAT && minecraft != null && minecraft.player != null) {
            minecraft.player.connection.sendChat("Auction started: " + selected.name()
                    + "! Minimum " + AuctionState.format(min) + ". /pay " + minecraft.player.getName().getString()
                    + " to bid. " + secs + "s left!");
        }
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta); // background + widgets

        g.fill(listX, listY, listX + listW, listY + listH, 0x88000000);
        g.enableScissor(listX, listY, listX + listW, listY + listH);
        int visible = listH / ROW_H + 1;
        for (int n = 0; n < visible; n++) {
            int idx = scroll + n;
            if (idx >= filtered.size()) break;
            Entry e = filtered.get(idx);
            int y = listY + n * ROW_H;
            boolean hover = mouseX >= listX && mouseX < listX + listW && mouseY >= y && mouseY < y + ROW_H;
            if (e == selected) g.fill(listX, y, listX + listW, y + ROW_H, 0x8800AA00);
            else if (hover) g.fill(listX, y, listX + listW, y + ROW_H, 0x44FFFFFF);
            g.item(e.stack(), listX + 2, y + 2);
            g.text(font, e.name(), listX + 24, y + 6, 0xFFFFFFFF, true);
        }
        g.disableScissor();

        int rx = width / 2 + 10;
        g.text(font, "Selected:", rx, 28, 0xFFAAAAAA, true);
        if (selected != null) {
            g.item(selected.stack(), rx + 50, 24);
            g.text(font, selected.name(), rx + 72, 28, 0xFFFFD700, true);
        } else {
            g.text(font, "(click an item)", rx + 50, 28, 0xFF888888, true);
        }
        g.text(font, "Timer (seconds)", rx, 78, 0xFFFFFFFF, true);
        g.text(font, "Minimum payment (e.g. 1000, 5K, 2M)", rx, 118, 0xFFFFFFFF, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (mx >= listX && mx < listX + listW && my >= listY && my < listY + listH) {
            int idx = scroll + (int) ((my - listY) / ROW_H);
            if (idx >= 0 && idx < filtered.size()) {
                selected = filtered.get(idx);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        int maxScroll = Math.max(0, filtered.size() - listH / ROW_H);
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(v) * 2));
        return true;
    }
}
