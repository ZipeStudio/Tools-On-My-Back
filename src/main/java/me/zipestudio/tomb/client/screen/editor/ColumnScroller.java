package me.zipestudio.tomb.client.screen.editor;

import net.minecraft.client.gui.components.AbstractWidget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class ColumnScroller {

    private static final int STEP = EditorLayout.ROW_HEIGHT + EditorLayout.ROW_GAP;
    private static final int BAR_WIDTH = 2;
    private static final int MIN_THUMB = 10;
    private static final int COLOR_TRACK = 0x66000000;
    private static final int COLOR_THUMB = 0xFFA0A0A0;
    private static final int COLOR_THUMB_ACTIVE = 0xFFE0E0E0;

    private final EditorLayout layout;
    private final boolean left;
    private final List<AbstractWidget> widgets = new ArrayList<>();

    private int scroll;
    private int content;
    private boolean dragging;
    private int grab;

    public ColumnScroller(EditorLayout layout, boolean left) {
        this.layout = layout;
        this.left = left;
    }

    public int scroll() {
        return scroll;
    }

    public void begin(EditorPainter painter) {
        widgets.clear();
        content = 0;
        painter.clipTo(layout.viewTop(), layout.viewBottom());
    }

    public void add(AbstractWidget widget) {
        widgets.add(widget);
    }

    public void end(EditorLayout.Column column, EditorPainter painter) {

        content = column.cursorY() + scroll - layout.frameTop + EditorLayout.FRAME_PAD - EditorLayout.ROW_GAP;
        painter.endClip();

        for (AbstractWidget widget : widgets) {
            boolean shown = widget.getY() < layout.viewBottom() && widget.getY() + widget.getHeight() > layout.viewTop();
            //? if >=26.4 {
            widget.setVisible(shown);
            //?} else {
            /*widget.visible = shown;
            *///?}
        }
    }

    public void reset() {
        widgets.clear();
        content = 0;
    }

    public boolean clamp() {
        int clamped = Math.min(Math.max(scroll, 0), maxScroll());
        boolean moved = clamped != scroll;

        scroll = clamped;
        return moved;
    }

    public boolean owns(Object widget) {
        return widgets.contains(widget);
    }

    public boolean inView(double mouseY) {
        return mouseY >= layout.viewTop() && mouseY < layout.viewBottom();
    }

    public boolean over(double mouseX, double mouseY) {
        return mouseX >= frameLeft() && mouseX < frameRight()
                && mouseY >= layout.frameTop && mouseY < layout.frameBottom;
    }

    public boolean scrollBy(double scrollY) {
        return scrollTo(scroll - (int) Math.signum(scrollY) * STEP);
    }

    public boolean startDrag(double mouseX, double mouseY) {

        dragging = false;
        if (!overBar(mouseX, mouseY)) return false;

        int[] thumb = thumb();
        boolean onThumb = mouseY >= thumb[0] && mouseY < thumb[0] + thumb[1];

        dragging = true;
        grab = onThumb ? (int) mouseY - thumb[0] : thumb[1] / 2;
        return true;
    }

    public boolean dragging() {
        return dragging;
    }

    public boolean drag(double mouseY) {

        int[] thumb = thumb();
        if (!dragging || thumb == null) return false;

        int track = layout.viewBottom() - layout.viewTop() - thumb[1];
        int thumbTop = Math.min(Math.max((int) mouseY - grab - layout.viewTop(), 0), track);

        return scrollTo(track <= 0 ? 0 : thumbTop * maxScroll() / track);
    }

    public void stopDrag() {
        dragging = false;
    }

    public void drawWidgets(EditorPainter painter, Consumer<AbstractWidget> draw) {

        painter.scissorOn(frameLeft(), layout.viewTop(), frameRight(), layout.viewBottom());
        for (AbstractWidget widget : widgets) {
            draw.accept(widget);
        }
        painter.scissorOff();
    }

    public void drawBar(EditorPainter painter, int mouseX, int mouseY) {

        int[] thumb = thumb();
        if (thumb == null) return;

        int x = frameRight() - BAR_WIDTH - 2;
        boolean active = dragging || overBar(mouseX, mouseY);

        painter.fill(x, layout.viewTop(), x + BAR_WIDTH, layout.viewBottom(), COLOR_TRACK);
        painter.fill(x, thumb[0], x + BAR_WIDTH, thumb[0] + thumb[1], active ? COLOR_THUMB_ACTIVE : COLOR_THUMB);
    }

    private boolean scrollTo(int value) {
        int clamped = Math.min(Math.max(value, 0), maxScroll());
        if (clamped == scroll) return false;

        scroll = clamped;
        return true;
    }

    private int maxScroll() {
        return Math.max(0, content - layout.viewHeight());
    }

    private int[] thumb() {

        int max = maxScroll();
        if (max == 0) return null;

        int view = layout.viewBottom() - layout.viewTop();
        int height = Math.max(MIN_THUMB, view * layout.viewHeight() / content);
        int top = layout.viewTop() + (view - height) * scroll / max;

        return new int[]{top, height};
    }

    private boolean overBar(double mouseX, double mouseY) {
        return thumb() != null && inView(mouseY)
                && mouseX >= frameRight() - EditorLayout.FRAME_PAD && mouseX < frameRight();
    }

    private int frameLeft() {
        return left ? layout.leftFrameLeft : layout.rightFrameLeft;
    }

    private int frameRight() {
        return left ? layout.leftFrameRight : layout.rightFrameRight;
    }
}