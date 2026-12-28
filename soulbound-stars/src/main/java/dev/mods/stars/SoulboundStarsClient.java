package dev.mods.stars;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ExtractItemDecorationsCallback;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class SoulboundStarsClient implements ClientModInitializer {
    private static final String[] STAR = {
            "...#...",
            "..###..",
            "#######",
            ".#####.",
            "..###..",
            ".##.##.",
            ".#...#."};

    @Override
    public void onInitializeClient() {
        ExtractItemDecorationsCallback.EVENT.register((graphics, font, stack, x, y) -> {
            if (stack.isEmpty()) return;
            // Gold = starred (top left). Purple = Soulbound enchant (top right).
            if (Stars.isStarred(stack)) draw(graphics, x, y, 0xFFFFD83D);
            if (Stars.isEnchanted(stack)) draw(graphics, x + 9, y, 0xFFC77DFF);
        });
    }

    private static void draw(GuiGraphicsExtractor graphics, int x, int y, int color) {
        // Dark outline first so the star shows up on any item.
        int[][] offsets = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] offset : offsets) pixels(graphics, x + offset[0], y + offset[1], 0xFF2B1D00);
        pixels(graphics, x, y, color);
    }

    private static void pixels(GuiGraphicsExtractor graphics, int x, int y, int color) {
        for (int row = 0; row < STAR.length; row++) {
            for (int col = 0; col < STAR[row].length(); col++) {
                if (STAR[row].charAt(col) == '#') {
                    graphics.fill(x + col, y + row, x + col + 1, y + row + 1, color);
                }
            }
        }
    }
}
