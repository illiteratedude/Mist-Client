package dev.mist;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;

public final class Clicks {
    private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();

    public static void record(int button) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null || !Mist.SETTINGS.enabled(Settings.Option.CPS)) return;
        if (button == InputConstants.MOUSE_BUTTON_LEFT) add(left);
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) add(right);
    }

    private static void add(ArrayDeque<Long> queue) {
        if (queue.size() == 100) queue.removeFirst();
        queue.addLast(System.nanoTime());
    }

    static int count(boolean primary) {
        var queue = primary ? left : right;
        long cutoff = System.nanoTime()-1_000_000_000L;
        while (!queue.isEmpty() && queue.getFirst()<cutoff) queue.removeFirst();
        return queue.size();
    }
}
