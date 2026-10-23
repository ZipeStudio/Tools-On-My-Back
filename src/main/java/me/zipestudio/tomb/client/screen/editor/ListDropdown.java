package me.zipestudio.tomb.client.screen.editor;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ListDropdown {

    private static final int COLOUR_BACKDROP = 0xF0100010;
    private static final int COLOUR_BORDER = 0xFF808080;
    private static final int COLOUR_HOVERED = 0x66FFFFFF;
    private static final int COLOUR_CHOSEN = 0x33FFFFFF;
    private static final int COLOUR_LABEL = 0xFFB0B0B0;
    private static final int COLOUR_LABEL_CHOSEN = 0xFFFFFFFF;
    private static final int COLOUR_THUMB = 0xFFA0A0A0;
    private static final int MAX_ROWS = 15;
    private static final int THUMB_WIDTH = 2;

    private boolean open;
    private int left;
    private int top;
    private int right;
    private int bottom;
    private int visibleRows;
    private int scroll;

    private List<String> values = List.of();
    private String chosen = "";
    private boolean remembersChoice = true;
    private Function<String, Component> labels = Component::literal;
    private Consumer<String> onPick = ignored -> {};
    private AbstractWidget owner;

    public boolean open() {
        return open;
    }

    public void toggle() {
        open = !open;
        if (open) scrollToChosen();
    }

    public void close() {
        open = false;
    }

    public void layout(AbstractWidget owner, int screenHeight, List<String> values, String chosen,
                       boolean remembersChoice, Function<String, Component> labels, Consumer<String> onPick) {
        this.owner = owner;
        this.values = values;
        this.remembersChoice = remembersChoice;
        this.chosen = remembersChoice ? chosen : "";
        this.labels = labels;
        this.onPick = onPick;

        int fitting = Math.max(1, (screenHeight - 2) / EditorLayout.DROPDOWN_ROW_HEIGHT);
        this.visibleRows = Math.max(1, Math.min(values.size(), Math.min(MAX_ROWS, fitting)));
        int height = visibleRows * EditorLayout.DROPDOWN_ROW_HEIGHT + 2;

        this.left = owner.getX();
        this.right = owner.getX() + owner.getWidth();

        int below = owner.getY() + owner.getHeight();
        if (below + height <= screenHeight) this.top = below;
        else if (owner.getY() - height >= 0) this.top = owner.getY() - height;
        else this.top = Math.max(0, screenHeight - height);
        this.bottom = top + height;

        scrollToChosen();
    }

    private void scrollToChosen() {
        int at = values.indexOf(chosen);
        scroll = Mth.clamp(at < 0 ? 0 : at - visibleRows / 2, 0, maxScroll());
    }

    private int maxScroll() {
        return Math.max(0, values.size() - visibleRows);
    }

    public boolean over(double mouseX, double mouseY) {
        return open && mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!open) return false;

        boolean onList = over(mouseX, mouseY);
        open = false;

        if (button == InputConstants.MOUSE_BUTTON_LEFT && onList) {
            String picked = valueAt(mouseY);
            if (picked != null) {
                if (remembersChoice) chosen = picked;
                onPick.accept(picked);
            }
            return true;
        }

        return owner != null && owner.isMouseOver(mouseX, mouseY);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!over(mouseX, mouseY)) return false;

        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
        return true;
    }

    private String valueAt(double mouseY) {
        int row = (int) ((mouseY - top - 1) / EditorLayout.DROPDOWN_ROW_HEIGHT);
        if (row < 0 || row >= visibleRows) return null;

        int index = scroll + row;
        return index < values.size() ? values.get(index) : null;
    }

    public void render(EditorPainter painter, int mouseX, int mouseY) {
        if (!open || values.isEmpty()) return;

        painter.raise();
        painter.overlayFill(left, top, right, bottom, COLOUR_BACKDROP);

        boolean scrolls = values.size() > visibleRows;
        int textRight = scrolls ? right - THUMB_WIDTH - 3 : right - 2;

        for (int row = 0; row < visibleRows && scroll + row < values.size(); row++) {
            int rowY = top + 1 + row * EditorLayout.DROPDOWN_ROW_HEIGHT;
            drawRow(painter, values.get(scroll + row), rowY, textRight, mouseX, mouseY);
        }

        if (scrolls) drawThumb(painter);

        painter.drawBorder(left, top, right, bottom, COLOUR_BORDER);
        painter.lower();
    }

    private void drawRow(EditorPainter painter, String value, int rowY, int textRight, int mouseX, int mouseY) {

        int rowBottom = rowY + EditorLayout.DROPDOWN_ROW_HEIGHT;
        boolean hovered = mouseX >= left && mouseX < right && mouseY >= rowY && mouseY < rowBottom;
        boolean picked = value.equals(chosen);

        if (hovered) painter.overlayFill(left + 1, rowY, right - 1, rowBottom, COLOUR_HOVERED);
        else if (picked) painter.overlayFill(left + 1, rowY, right - 1, rowBottom, COLOUR_CHOSEN);

        painter.scrollingText(labels.apply(value), left + 5, rowY, textRight, rowBottom, rowY + 2,
                picked ? COLOUR_LABEL_CHOSEN : COLOUR_LABEL);
    }

    private void drawThumb(EditorPainter painter) {

        int trackHeight = bottom - top - 2;
        int thumbHeight = Math.max(6, trackHeight * visibleRows / values.size());
        int thumbY = top + 1 + (trackHeight - thumbHeight) * scroll / maxScroll();

        painter.overlayFill(right - THUMB_WIDTH - 1, thumbY, right - 1, thumbY + thumbHeight, COLOUR_THUMB);
    }
}
