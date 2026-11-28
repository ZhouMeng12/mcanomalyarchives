package net.mcreator.mcanomalyarchives.client;

import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import net.mcreator.mcanomalyarchives.client.hud.*;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModDataComponents;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModMobEffects;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class SanityMonitorHudOverlay {

    private static final int FRAME_COLOR = 0xFFFFFFFF;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int HUD_MARGIN = 12;

    // Pixel circle: 12x12 logical pixels rendered at 2x scale = 24x24 canvas
    private static final int CIRCLE_SIZE = 12;
    private static final int CIRCLE_PX = 2; // pixel scale
    private static final int CIRCLE_CANVAS = CIRCLE_SIZE * CIRCLE_PX; // 24

    // Pre-computed 12x12 pixel circle pattern
    private static final int[][] CIRCLE_PATTERN = {
        {0,0,0,0,1,1,1,1,0,0,0,0},
        {0,0,1,1,1,1,1,1,1,1,0,0},
        {0,1,1,1,1,1,1,1,1,1,1,0},
        {0,1,1,1,1,1,1,1,1,1,1,0},
        {1,1,1,1,1,1,1,1,1,1,1,1},
        {1,1,1,1,1,1,1,1,1,1,1,1},
        {1,1,1,1,1,1,1,1,1,1,1,1},
        {1,1,1,1,1,1,1,1,1,1,1,1},
        {0,1,1,1,1,1,1,1,1,1,1,0},
        {0,1,1,1,1,1,1,1,1,1,1,0},
        {0,0,1,1,1,1,1,1,1,1,0,0},
        {0,0,0,0,1,1,1,1,0,0,0,0},
    };

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm");

    public static void init() {
        if (FMLEnvironment.dist.isClient()) {
            NeoForge.EVENT_BUS.register(new SanityMonitorHudOverlay());
        }
    }

    @SubscribeEvent
    public void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) return;
        if (player.isSpectator()) return;

        ItemStack detector = SanityMonitorDetector.getDetectorItemStack(player);
        if (detector == null) return;

        // 电量由服务端扣减（DetectorEnergyHandler），HUD 只读
        int energy = getEnergy(detector);
        if (energy <= 0) return;

        int sanity = SanityClientHandler.getCachedSanity();
        GuiGraphics graphics = event.getGuiGraphics();

        renderSciFiHud(graphics, sanity, energy, detector, player);
    }

    private void renderSciFiHud(GuiGraphics graphics, int sanity, int energy, ItemStack detector, LocalPlayer player) {
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int borderSize = 2;
        int m = HUD_MARGIN;

        drawBorder(graphics, borderSize, m, w, h);
        renderTopLeft(graphics, sanity, detector, m);
        renderTopRight(graphics, sanity, player, m);
        renderBottomLeft(graphics, energy, m);
        renderBottomRight(graphics, m);
        drawDiagonalLines(graphics, m, w, h);
    }

    // === Border & Decor ===

    private void drawBorder(GuiGraphics graphics, int borderSize, int m, int w, int h) {
        int color = FRAME_COLOR;
        graphics.fill(m, m, w - m, m + borderSize, color);
        graphics.fill(m, h - m - borderSize, w - m, h - m, color);
        graphics.fill(m, m, m + borderSize, h - m, color);
        graphics.fill(w - m - borderSize, m, w - m, h - m, color);
    }

    // Four solid inward guides, matching the monitor frame in the source footage.
    private void drawDiagonalLines(GuiGraphics graphics, int m, int w, int h) {
        int outerX = Math.max(m + 20, Math.round(w * .085f));
        int innerX = Math.round(w * .362f);
        int upperOuter = Math.round(h * .245f);
        int upperInner = Math.round(h * .38f);
        drawGuide(graphics, outerX, upperOuter, innerX, upperInner);
        drawGuide(graphics, w - outerX, upperOuter, w - innerX, upperInner);
        drawGuide(graphics, outerX, h - upperOuter, innerX, h - upperInner);
        drawGuide(graphics, w - outerX, h - upperOuter, w - innerX, h - upperInner);
    }

    private void drawGuide(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 0 : (float) i / steps;
            int x = Math.round(x0 + (x1 - x0) * t);
            int y = Math.round(y0 + (y1 - y0) * t);
            graphics.fill(x, y, x + 1, y + 2, FRAME_COLOR);
        }
    }

    // === Top Left: Pixel Circle Indicator + Title ===

    private void renderTopLeft(GuiGraphics graphics, int sanity, ItemStack detector, int m) {
        int margin = m + 14;
        Minecraft mc = Minecraft.getInstance();

        // Draw pixel circle indicator
        int circleColor = NordIndexResolver.getColor(sanity);

        int circleX = margin;
        int circleY = margin;

        for (int py = 0; py < CIRCLE_SIZE; py++) {
            for (int px = 0; px < CIRCLE_SIZE; px++) {
                if (CIRCLE_PATTERN[py][px] != 0) {
                    graphics.fill(
                        circleX + px * CIRCLE_PX,
                        circleY + py * CIRCLE_PX,
                        circleX + (px + 1) * CIRCLE_PX,
                        circleY + (py + 1) * CIRCLE_PX,
                        (px < 2 || py > 9) ? 0xFF839315 : circleColor
                    );
                }
            }
        }

        // Draw title with serial
        String serial = getSerial(detector);
        String title = "神经监控-" + serial;
        graphics.pose().pushPose();
        graphics.pose().translate(circleX + CIRCLE_CANVAS + 8, margin + 5, 0);
        float titleScale = Math.min(1.5f, Math.max(.8f, graphics.guiWidth() / 420f));
        graphics.pose().scale(titleScale, titleScale, 1);
        graphics.drawString(mc.font, title, 0, 0, TEXT_COLOR, false);
        graphics.pose().popPose();
    }

    // === Top Right: Nord Index + Landa Index ===

    private void renderTopRight(GuiGraphics graphics, int sanity, LocalPlayer player, int m) {
        int margin = m + 10;
        int w = graphics.guiWidth();
        Minecraft mc = Minecraft.getInstance();

        String nordText = NordIndexResolver.getText(sanity);

        String nordLine = "诺德指数: " + nordText;
        int nordWidth = mc.font.width(nordLine);
        String emotionLine = "塔斯波域: " + net.mcreator.mcanomalyarchives.sanity.MentalRules.EMOTIONS[SanityClientHandler.emotion]
                + SanityClientHandler.emotionStrength + "%";
        int columnX = w - margin - Math.max(nordWidth, mc.font.width(emotionLine));
        graphics.drawString(mc.font, nordLine, columnX, margin, TEXT_COLOR, false);
        graphics.drawString(mc.font, emotionLine, columnX, margin + mc.font.lineHeight + 4, TEXT_COLOR, false);

        graphics.drawString(mc.font, net.mcreator.mcanomalyarchives.sanity.MentalRules.RECOVERY[SanityClientHandler.recovery],
                columnX, margin + (mc.font.lineHeight + 4) * 2, 0xFFCBD4C1, false);
        // Landa index (addiction)
        int addictionLevel = 0;
        var effect = player.getEffect(McanomalyarchivesModMobEffects.ADDICTE);
        if (effect != null) {
            addictionLevel = effect.getAmplifier() + 1;
        }
        double landa = LandaIndex.fromEffect(addictionLevel);
        if (landa > 0) {
            String landaLine = "兰达指数: " + String.format("%.1f", landa);
            int landaWidth = mc.font.width(landaLine);
            graphics.drawString(mc.font, landaLine, w - margin - landaWidth, margin + (mc.font.lineHeight + 4) * 3, TEXT_COLOR);
        }
    }

    // === Bottom Left: Battery ===

    private void renderBottomLeft(GuiGraphics graphics, int energy, int m) {
        final int margin = m + 14;
        final int segments = 4;
        final int segWidth = 14;
        final int segHeight = 25;
        final int gap = 3;
        final int h = graphics.guiHeight();

        int totalWidth = segments * segWidth + (segments - 1) * gap;
        int batteryH = segHeight + 4; // + padding
        int batteryW = totalWidth + 4;
        int x = margin;
        int y = h - margin - batteryH;

        // Battery body border
        graphics.fill(x, y, x + batteryW, y + 1, FRAME_COLOR);       // top
        graphics.fill(x, y + batteryH - 1, x + batteryW, y + batteryH, FRAME_COLOR); // bottom
        graphics.fill(x, y, x + 1, y + batteryH, FRAME_COLOR);        // left
        graphics.fill(x + batteryW - 1, y, x + batteryW, y + batteryH, FRAME_COLOR); // right

        // Battery nub (right side bump)
        int nubW = 4;
        int nubH = 8;
        int nubX = x + batteryW;
        int nubY = y + (batteryH - nubH) / 2;
        graphics.fill(nubX, nubY, nubX + nubW, nubY + 1, FRAME_COLOR);
        graphics.fill(nubX, nubY + nubH - 1, nubX + nubW, nubY + nubH, FRAME_COLOR);
        graphics.fill(nubX + nubW - 1, nubY, nubX + nubW, nubY + nubH, FRAME_COLOR);

        // Segments
        int segCount = EnergyVisuals.getSegmentCount(energy, McanomalyarchivesModDataComponents.MAX_ENERGY);
        int segX = x + 2;
        int segY = y + 2;
        for (int i = 0; i < segments; i++) {
            if (i < segCount) {
                graphics.fill(segX, segY, segX + segWidth, segY + segHeight, 0xFFFFFFFF);
            }
            segX += segWidth + gap;
        }
    }

    // === Bottom Right: DateTime ===

    private void renderBottomRight(GuiGraphics graphics, int m) {
        int margin = m + 10;
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        Minecraft mc = Minecraft.getInstance();

        String time = LocalDateTime.now().format(TIME_FORMAT);
        int textX = w - margin - mc.font.width(time);
        int textY = h - margin - mc.font.lineHeight;

        graphics.drawString(mc.font, time, textX, textY, TEXT_COLOR);
    }

    // === Energy & Serial helpers (inlined from DetecterItem to survive MCreator overwrites) ===

    private static int getEnergy(ItemStack stack) {
        Integer energy = stack.get(McanomalyarchivesModDataComponents.ENERGY);
        if (energy == null) {
            energy = McanomalyarchivesModDataComponents.MAX_ENERGY;
            stack.set(McanomalyarchivesModDataComponents.ENERGY, energy);
        }
        return energy;
    }

    @SuppressWarnings("unused")
    private static int consumeEnergy(ItemStack stack) {
        // 客户端不再扣电，扣电已移至服务端 DetectorEnergyHandler
        return getEnergy(stack);
    }

    private static String getSerial(ItemStack stack) {
        String serial = stack.get(McanomalyarchivesModDataComponents.SERIAL_NUMBER);
        if (serial == null) {
            serial = SerialGenerator.generate();
            stack.set(McanomalyarchivesModDataComponents.SERIAL_NUMBER, serial);
        }
        return serial;
    }
}
