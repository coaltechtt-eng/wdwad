package com.example.auction;

import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AuctionState {
    // Adjust this if Donut SMP's /pay message looks different. Group 1 = name, group 2 = amount.
    public static final Pattern PAY_PATTERN =
            Pattern.compile("(\\w{3,16}) paid you \\$?([\\d,.]+\\s?[KkMmBb]?)");

    public boolean active = false;
    public ItemStack stack = ItemStack.EMPTY;
    public String itemName = "";
    public long endTimeMs;
    public double minimum;
    public final Map<String, Double> bids = new HashMap<>();

    // Winner display
    public String winner = null;
    public double winnerAmount = 0;
    public long winnerShowUntilMs = 0;

    public void start(ItemStack stack, int seconds, double minimum) {
        this.stack = stack;
        this.itemName = stack.getHoverName().getString();
        this.minimum = minimum;
        this.endTimeMs = System.currentTimeMillis() + seconds * 1000L;
        this.bids.clear();
        this.winner = null;
        this.active = true;
    }

    public void cancel() {
        active = false;
        bids.clear();
    }

    public long secondsLeft() {
        return Math.max(0, (endTimeMs - System.currentTimeMillis() + 999) / 1000);
    }

    /** Returns true if the message was a valid bid. */
    public boolean handleChat(String message) {
        if (!active) return false;
        Matcher m = PAY_PATTERN.matcher(message);
        if (!m.find()) return false;
        double amount = parseAmount(m.group(2));
        if (amount < minimum) return false;
        bids.merge(m.group(1), amount, Double::sum);
        return true;
    }

    public List<Map.Entry<String, Double>> leaderboard() {
        List<Map.Entry<String, Double>> list = new ArrayList<>(bids.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list;
    }

    /** Parses things like 1,500  /  2.5K  /  3M  /  1B. Returns 0 on failure. */
    public static double parseAmount(String raw) {
        try {
            String s = raw.trim().replace(",", "").toUpperCase();
            double mult = 1;
            if (s.endsWith("K")) { mult = 1_000; s = s.substring(0, s.length() - 1); }
            else if (s.endsWith("M")) { mult = 1_000_000; s = s.substring(0, s.length() - 1); }
            else if (s.endsWith("B")) { mult = 1_000_000_000; s = s.substring(0, s.length() - 1); }
            return Double.parseDouble(s.trim()) * mult;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String format(double v) {
        if (v >= 1_000_000_000) return String.format("%.2fB", v / 1_000_000_000);
        if (v >= 1_000_000) return String.format("%.2fM", v / 1_000_000);
        if (v >= 1_000) return String.format("%.1fK", v / 1_000);
        return String.format("%.0f", v);
    }
}
