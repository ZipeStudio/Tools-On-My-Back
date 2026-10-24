package me.zipestudio.tomb.client.screen.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
 *///?}
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class EditorPainter {

    private static final int COLOR_BORDER = 0xFF555555;
    private static final int COLOR_BACKDROP = 0x66000000;
    private static final int COLOR_HEADING = 0xFFB0B0B0;
    private static final float RAISED_Z = 300.0F;

    private final Minecraft minecraft;
    private final Font font;

    private final List<Panel> panels = new ArrayList<>();
    private final List<Rule> rules = new ArrayList<>();
    private final List<Heading> headings = new ArrayList<>();
    private Clip activeClip;

    //? if >=26.1 {
    private GuiGraphicsExtractor graphics;

    public void target(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }
    //?} else {
    /*private GuiGraphics graphics;

    public void target(GuiGraphics graphics) {
        this.graphics = graphics;
    }
    *///?}

    public EditorPainter(Minecraft minecraft, Font font) {
        this.minecraft = minecraft;
        this.font = font;
    }

    public void clear() {
        panels.clear();
        rules.clear();
        headings.clear();
        activeClip = null;
    }

    public void clipTo(int top, int bottom) {
        activeClip = new Clip(top, bottom);
    }

    public void endClip() {
        activeClip = null;
    }

    public void panel(int left, int top, int right, int bottom) {
        panels.add(new Panel(left, top, right, bottom, true, activeClip));
    }

    public void frame(int left, int top, int right, int bottom) {
        panels.add(new Panel(left, top, right, bottom, false, activeClip));
    }

    public void rule(int x, int y, int width) {
        rules.add(new Rule(x, y, width, activeClip));
    }

    public void heading(Component label, int x, int y, int width, boolean centered) {
        headings.add(new Heading(label, x, y, width, centered, activeClip));
    }

    public void drawBackdrops() {
        for (Panel panel : panels) {
            if (panel.filled()) fill(panel.left(), panel.top(), panel.right(), panel.bottom(), COLOR_BACKDROP);
        }
    }

    public void drawRules() {
        for (Rule rule : rules) {
            if (!Clip.shows(rule.clip(), rule.y(), 1)) continue;

            fill(rule.x(), rule.y(), rule.x() + rule.width(), rule.y() + 1, COLOR_BORDER);
        }
    }

    public void drawHeadings() {
        for (Heading heading : headings) {
            if (!Clip.shows(heading.clip(), heading.y(), font.lineHeight)) continue;

            if (heading.centered()) {
                centeredText(heading.label(), heading.x() + heading.width() / 2, heading.y(), COLOR_HEADING);
            } else {
                text(heading.label(), heading.x(), heading.y(), COLOR_HEADING);
            }
        }
    }

    public void drawFrames() {
        for (Panel panel : panels) {
            if (panel.clip() == null) drawBorder(panel.left(), panel.top(), panel.right(), panel.bottom(), COLOR_BORDER);
            else drawClippedBorder(panel, panel.clip());
        }
    }

    private void drawClippedBorder(Panel panel, Clip clip) {

        int top = Math.max(panel.top(), clip.top());
        int bottom = Math.min(panel.bottom(), clip.bottom());
        if (bottom <= top) return;

        if (panel.top() >= clip.top()) overlayFill(panel.left(), top, panel.right(), top + 1, COLOR_BORDER);
        if (panel.bottom() <= clip.bottom()) overlayFill(panel.left(), bottom - 1, panel.right(), bottom, COLOR_BORDER);

        overlayFill(panel.left(), top, panel.left() + 1, bottom, COLOR_BORDER);
        overlayFill(panel.right() - 1, top, panel.right(), bottom, COLOR_BORDER);
    }

    public void drawBorder(int left, int top, int right, int bottom, int color) {
        overlayFill(left, top, right, top + 1, color);
        overlayFill(left, bottom - 1, right, bottom, color);
        overlayFill(left, top, left + 1, bottom, color);
        overlayFill(right - 1, top, right, bottom, color);
    }

    public void fill(int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, bottom, color);
    }

    public void overlayFill(int left, int top, int right, int bottom, int color) {
        //? if >=1.21.5 {
        graphics.fill(left, top, right, bottom, color);
        //?} else {
        /*graphics.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), left, top, right, bottom, color);
        *///?}
    }

    //? if >=26.1 {
    public void text(Component label, int x, int y, int color) {
        graphics.text(font, label, x, y, color);
    }

    public void centeredText(Component label, int centerX, int y, int color) {
        graphics.centeredText(font, label, centerX, y, color);
    }

    public void centeredLine(FormattedCharSequence line, int centerX, int y, int color) {
        graphics.centeredText(font, line, centerX, y, color);
    }

    public void item(ItemStack stack, int x, int y) {
        graphics.item(stack, x, y);
    }
    //?} else {
    /*public void text(Component label, int x, int y, int color) {
        graphics.drawString(font, label, x, y, color);
    }

    public void centeredText(Component label, int centerX, int y, int color) {
        graphics.drawCenteredString(font, label, centerX, y, color);
    }

    public void centeredLine(FormattedCharSequence line, int centerX, int y, int color) {
        graphics.drawCenteredString(font, line, centerX, y, color);
    }

    public void item(ItemStack stack, int x, int y) {
        graphics.renderItem(stack, x, y);
    }
    *///?}

    public void tooltip(Component text, int mouseX, int mouseY) {
        //? if >=1.21.6 {
        graphics.setTooltipForNextFrame(font, font.split(text, EditorLayout.TOOLTIP_WIDTH), mouseX, mouseY);
        //?} else {
        /*graphics.renderTooltip(font, font.split(text, EditorLayout.TOOLTIP_WIDTH), mouseX, mouseY);
        *///?}
    }

    public void itemTooltip(ItemStack stack, List<Component> extra, int mouseX, int mouseY) {
        //? if >=1.21.6 {
        graphics.setTooltipForNextFrame(font, itemLines(stack, extra), stack.getTooltipImage(), mouseX, mouseY);
        //?} else {
        /*graphics.renderTooltip(font, itemLines(stack, extra), stack.getTooltipImage(), mouseX, mouseY);
        *///?}
    }

    private List<Component> itemLines(ItemStack stack, List<Component> extra) {
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, stack));
        lines.addAll(extra);
        return lines;
    }

    public void centeredWrapped(Component label, int left, int right, int y, int color) {
        int centerX = (left + right) / 2;
        int line = y;

        for (FormattedCharSequence part : font.split(label, right - left)) {
            centeredLine(part, centerX, line, color);
            line += 10;
        }
    }

    public void scrollingText(Component label, int left, int top, int right, int bottom,
                              int textY, int color) {

        int overflow = font.width(label) - (right - left);
        if (overflow <= 0) {
            text(label, left, textY, color);
            return;
        }

        double seconds = System.currentTimeMillis() / 1000.0D;
        double period = Math.max(overflow * 0.5D, 3.0D);
        double eased = Math.sin((Math.PI / 2D) * Math.cos((Math.PI * 2D) * seconds / period)) / 2.0D + 0.5D;

        scissorOn(left, top, right, bottom);
        text(label, left - (int) (eased * overflow), textY, color);
        scissorOff();
    }

    public void scissorOn(int left, int top, int right, int bottom) {
        graphics.enableScissor(left, top, right, bottom);
    }

    public void scissorOff() {
        graphics.disableScissor();
    }

    public void raise() {
        //? if <1.21.6 {
        /*graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, RAISED_Z);
        *///?}
    }

    public void lower() {
        //? if <1.21.6 {
        /*graphics.pose().popPose();
        *///?}
    }

    //? if >=26.1 {
    public void entity(LivingEntity entity, float partialTick, boolean crouching, float scale,
                       Vector3f translate, Quaternionf pose, Quaternionf camera,
                       int left, int top, int right, int bottom) {
        net.minecraft.client.renderer.entity.state.EntityRenderState state =
                minecraft.getEntityRenderDispatcher().extractEntity(entity, partialTick);
        applyCrouch(state, crouching);
        graphics.entity(state, scale, translate, pose, camera, left, top, right, bottom);
    }
    //?} else if >=1.21.9 {
    /*public void entity(LivingEntity entity, float partialTick, boolean crouching, float scale,
                       Vector3f translate, Quaternionf pose, Quaternionf camera,
                       int left, int top, int right, int bottom) {
        net.minecraft.client.renderer.entity.state.EntityRenderState state =
                minecraft.getEntityRenderDispatcher().extractEntity(entity, partialTick);
        applyCrouch(state, crouching);
        state.lightCoords = net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
        graphics.submitEntityRenderState(state, scale, translate, pose, camera, left, top, right, bottom);
    }
    *///?} else if >=1.21.6 {
    /*public void entity(LivingEntity entity, float partialTick, boolean crouching, float scale,
                       Vector3f translate, Quaternionf pose, Quaternionf camera,
                       int left, int top, int right, int bottom) {
        InventoryScreen.renderEntityInInventory(graphics, left, top, right, bottom, scale, translate, pose,
                camera, entity);
    }
    *///?} else {
    /*public void entity(LivingEntity entity, float partialTick, boolean crouching, float scale,
                       Vector3f translate, Quaternionf pose, Quaternionf camera,
                       int left, int top, int right, int bottom) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, scale);
        graphics.enableScissor(left + 1, top + 1, right - 1, bottom);
        int centerX = (left + right) / 2;
        int centerY = (top + bottom) / 2;
        //? if >=1.21 {
        InventoryScreen.renderEntityInInventory(graphics, centerX, centerY, (int) scale,
                translate, pose, camera, entity);
        //?} else {
        /^InventoryScreen.renderEntityInInventory(graphics, centerX,
                centerY + Math.round(translate.y() * scale), (int) scale, pose, camera, entity);
        ^///?}
        graphics.disableScissor();
        graphics.pose().popPose();
    }
    *///?}

    //? if >=1.21.9 {
    private static void applyCrouch(net.minecraft.client.renderer.entity.state.EntityRenderState state,
                                    boolean crouching) {
        if (state instanceof net.minecraft.client.renderer.entity.state.HumanoidRenderState humanoid) {
            humanoid.isCrouching = crouching;
        }
    }
    //?}

    private record Panel(int left, int top, int right, int bottom, boolean filled, Clip clip) {
    }

    private record Rule(int x, int y, int width, Clip clip) {
    }

    private record Heading(Component label, int x, int y, int width, boolean centered, Clip clip) {
    }

    private record Clip(int top, int bottom) {

        static boolean shows(Clip clip, int y, int height) {
            return clip == null || (y >= clip.top() && y + height <= clip.bottom());
        }
    }
}
