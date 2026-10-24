package me.zipestudio.tomb.client.screen.editor;

import com.mojang.blaze3d.platform.InputConstants;
import me.zipestudio.tomb.TOMBServer;
import me.zipestudio.tomb.config.ConfigHandler;
import me.zipestudio.tomb.config.ToolEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class EntryGridPanel {

    public enum Press {
        IGNORED,
        HANDLED,
        REBUILD
    }

    private static final int COLOR_SELECTED = 0x66FFFFFF;
    private static final int COLOR_HOVERED = 0x33FFFFFF;
    private static final int COLOR_TRACK = 0x66000000;
    private static final int COLOR_THUMB = 0xFFA0A0A0;
    private static final int COLOR_DISABLED_VEIL = 0x99101010;
    private static final int COLOR_PLACEHOLDER = 0xFF808080;
    private static final int COLOR_EMPTY = 0xFFB0B0B0;
    private static final int COLOR_GROUP = 0xFFFFAA00;
    private static final long CYCLE_MS = 1000L;

    private final EditorSession session;

    private int left;
    private int top;
    private int right;
    private int bottom;
    private int cellsLeft;
    private int cellsTop;
    private int columns = 1;
    private int rows = 1;
    private int scroll;
    private boolean draggingScrollbar;
    private int dragFrom = -1;

    private boolean pickerOpen;
    private final List<ItemStack> pickerStacks = new ArrayList<>();

    private final List<Integer> shown = new ArrayList<>();
    private String query = "";

    private final Map<ToolEntry, ItemStack> iconCache = new IdentityHashMap<>();
    private final Map<ToolEntry, String> iconKey = new IdentityHashMap<>();
    private final Map<String, ItemStack> groupIcons = new HashMap<>();
    private final Map<ToolEntry, Long> cycleResume = new IdentityHashMap<>();

    public EntryGridPanel(EditorSession session) {
        this.session = session;
    }

    public boolean pickerOpen() {
        return pickerOpen;
    }

    public String query() {
        return query;
    }

    public void search(String value) {
        query = value;
        scroll = 0;
        refilter();
    }

    private void refilter() {

        shown.clear();
        String needle = query.trim().toLowerCase(Locale.ROOT);

        List<ToolEntry> entries = session.entries();
        for (int i = 0; i < entries.size(); i++) {
            if (needle.isEmpty() || matches(entries.get(i), needle)) shown.add(i);
        }
    }

    private boolean matches(ToolEntry entry, String needle) {

        String id = entry.getItemId() == null ? "" : entry.getItemId();
        if (id.toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (nameContains(icon(entry), needle)) return true;

        for (String member : ConfigHandler.itemList(entry.getScope())) {
            if (ConfigHandler.memberId(member).contains(needle) || nameContains(groupIcon(member), needle)) return true;
        }

        return false;
    }

    private static boolean nameContains(ItemStack stack, String needle) {
        return !stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(needle);
    }

    private boolean filtered() {
        return !query.isBlank();
    }

    private ToolEntry entryOf(int cell) {
        return session.entries().get(shown.get(cell));
    }

    public void layout(EditorLayout layout, int top, int buttonsTop, EditorPainter painter) {
        iconCache.clear();
        iconKey.clear();

        this.left = layout.leftColumnX;
        this.top = top;
        this.right = layout.leftColumnX + layout.leftWidth;

        int cellsWidth = layout.leftWidth - 2 - EditorLayout.GRID_GUTTER;
        this.columns = Math.max(1, cellsWidth / EditorLayout.CELL_SIZE);
        this.rows = Math.max(1, (buttonsTop - EditorLayout.GROUP_GAP - top - 2) / EditorLayout.CELL_SIZE);

        this.cellsLeft = left + 1 + (right - left - 2 - columns * EditorLayout.CELL_SIZE) / 2;
        this.cellsTop = top + 1;
        this.bottom = Math.max(top + rows * EditorLayout.CELL_SIZE + 2, buttonsTop - EditorLayout.GROUP_GAP);

        painter.frame(left, top, right, bottom);
        refilter();
        if (!pickerOpen) scrollToSelected();
    }

    public void openPicker(Minecraft minecraft) {

        pickerStacks.clear();
        pickerStacks.addAll(EditorSession.inventoryStacks(minecraft));

        scroll = 0;
        pickerOpen = true;
    }

    public void closePicker() {
        pickerOpen = false;
        pickerStacks.clear();
        scroll = 0;
    }

    public Press mousePressed(double mouseX, double mouseY, int button) {

        dragFrom = -1;
        if (button == InputConstants.MOUSE_BUTTON_LEFT && overScrollbar(mouseX, mouseY)) {
            draggingScrollbar = true;
            scrollFromMouse(mouseY);
            return Press.HANDLED;
        }

        draggingScrollbar = false;
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !over(mouseX, mouseY)) return Press.IGNORED;

        int cell = entryAt(mouseX, mouseY);
        if (cell < 0) return Press.IGNORED;

        if (pickerOpen) {
            ItemStack chosen = pickerStacks.get(cell);
            closePicker();
            session.addFromStack(chosen);
            return Press.REBUILD;
        }

        session.select(shown.get(cell));
        dragFrom = filtered() ? -1 : session.index();
        return Press.REBUILD;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;

        if (draggingScrollbar) {
            scrollFromMouse(mouseY);
            return true;
        }

        if (dragFrom >= 0 && !pickerOpen) {
            int target = dropTargetAt(mouseX, mouseY);
            if (target >= 0 && target != dragFrom) {
                session.move(dragFrom, target);
                dragFrom = target;
                scrollToSelected();
            }
            return true;
        }

        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!over(mouseX, mouseY)) return false;

        int max = Math.max(0, rowCount() - rows);
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, max);
        return true;
    }

    public boolean over(double mouseX, double mouseY) {
        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        return rowCount() > rows
                && mouseX >= cellsLeft + columns * EditorLayout.CELL_SIZE && mouseX <= right
                && mouseY >= top && mouseY <= bottom;
    }

    private int entryAt(double mouseX, double mouseY) {
        int cell = cellAt(mouseX, mouseY);
        return cell >= 0 && cell < cellCount() ? cell : -1;
    }

    private int dropTargetAt(double mouseX, double mouseY) {
        int cell = cellAt(mouseX, mouseY);
        return cell < 0 ? -1 : Math.min(cell, session.entries().size() - 1);
    }

    private int cellAt(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - cellsLeft) / EditorLayout.CELL_SIZE);
        int row = (int) Math.floor((mouseY - cellsTop) / EditorLayout.CELL_SIZE);
        if (column < 0 || column >= columns || row < 0 || row > rows) return -1;

        return (scroll + row) * columns + column;
    }

    private void scrollFromMouse(double mouseY) {

        int total = rowCount();
        int max = Math.max(0, total - rows);
        if (max == 0) {
            scroll = 0;
            return;
        }

        int trackHeight = bottom - top - 2;
        int thumbHeight = Math.max(6, trackHeight * rows / total);
        double span = trackHeight - thumbHeight;
        double offset = mouseY - (top + 1) - thumbHeight / 2.0;

        scroll = span <= 0 ? 0 : Mth.clamp((int) Math.round(offset / span * max), 0, max);
    }

    private void scrollToSelected() {

        int max = Math.max(0, rowCount() - rows);
        int position = shown.indexOf(session.index());

        if (position >= 0) {
            int row = position / columns;
            if (row < scroll) scroll = row;
            if (row >= scroll + rows) scroll = row - rows + 1;
        }
        scroll = Mth.clamp(scroll, 0, max);
    }

    private int cellCount() {
        return pickerOpen ? pickerStacks.size() : shown.size();
    }

    private int rowCount() {
        return (cellCount() + columns - 1) / columns;
    }

    private ItemStack stackAt(int cell) {
        return pickerOpen ? pickerStacks.get(cell) : icon(entryOf(cell));
    }

    private ItemStack icon(ToolEntry entry) {
        String key = entry.getItemId() + "|" + entry.getComponents()
                + entry.isMatchName() + entry.isMatchModelData() + entry.isMatchItemModel();

        if (!key.equals(iconKey.get(entry))) {
            iconKey.put(entry, key);
            iconCache.put(entry, ConfigHandler.buildStack(entry));
        }

        return iconCache.get(entry);
    }

    public void drawTooltip(EditorPainter painter, int cell, int mouseX, int mouseY) {

        if (pickerOpen) {
            painter.itemTooltip(pickerStacks.get(cell), List.of(), mouseX, mouseY);
            return;
        }

        ToolEntry entry = entryOf(cell);
        String id = entry.getItemId();
        if (id == null || id.isEmpty()) {
            painter.tooltip(TOMBServer.text("editor.entry.empty"), mouseX, mouseY);
            return;
        }

        ItemStack stack = icon(entry);
        if (stack.isEmpty()) {
            painter.tooltip(Component.literal(id).withStyle(ChatFormatting.GRAY), mouseX, mouseY);
            return;
        }

        List<String> group = groupOf(cell);
        List<Component> extra = group.isEmpty()
                ? List.of()
                : List.of(TOMBServer.text("editor.entry.more", group.size() - 1).withStyle(ChatFormatting.GRAY));

        painter.itemTooltip(stack, extra, mouseX, mouseY);
    }

    private List<String> groupOf(int cell) {
        if (pickerOpen) return List.of();

        List<String> ids = ConfigHandler.itemList(entryOf(cell).getScope());
        return ids.size() > 1 ? ids : List.of();
    }

    private ItemStack groupIcon(String id) {
        return groupIcons.computeIfAbsent(id, ConfigHandler::stackOf);
    }

    public int render(EditorPainter painter, int mouseX, int mouseY) {

        drawScrollbar(painter);

        int hovered = over(mouseX, mouseY) ? entryAt(mouseX, mouseY) : -1;
        if (pickerOpen && pickerStacks.isEmpty()) {
            painter.centeredWrapped(TOMBServer.text("editor.picker.empty"), left + 2, right - 2, top + 6, COLOR_EMPTY);
            return -1;
        }

        if (!pickerOpen && shown.isEmpty() && filtered()) {
            painter.centeredWrapped(TOMBServer.text("editor.entries.no_match"), left + 2, right - 2, top + 6, COLOR_EMPTY);
            return -1;
        }

        painter.scissorOn(left + 1, top + 1, right - 1, bottom - 1);
        int count = cellCount();
        for (int row = 0; row <= rows; row++) {
            for (int column = 0; column < columns; column++) {
                int cell = (scroll + row) * columns + column;
                if (cell >= count) {
                    painter.scissorOff();
                    return hovered;
                }
                drawCell(painter, cell, cellsLeft + column * EditorLayout.CELL_SIZE,
                        cellsTop + row * EditorLayout.CELL_SIZE, hovered);
            }
        }
        painter.scissorOff();

        return hovered;
    }

    private void drawScrollbar(EditorPainter painter) {

        int total = rowCount();
        if (total <= rows) return;

        int trackX = right - 4;
        int trackHeight = bottom - top - 2;
        painter.fill(trackX, top + 1, right - 1, bottom - 1, COLOR_TRACK);

        int thumbHeight = Math.max(6, trackHeight * rows / total);
        int thumbY = top + 1 + (trackHeight - thumbHeight) * scroll / (total - rows);
        painter.fill(trackX, thumbY, right - 1, thumbY + thumbHeight, COLOR_THUMB);
    }

    private ItemStack cycledIcon(ToolEntry entry, List<String> group, ItemStack own, boolean hovered) {

        long now = System.currentTimeMillis();
        if (hovered) {
            cycleResume.put(entry, now + CYCLE_MS);
            return own;
        }

        long resume = cycleResume.getOrDefault(entry, 0L);
        if (now < resume) return own;

        int start = Math.max(0, group.indexOf(entry.getItemId()));
        int step = (int) ((now - resume) / CYCLE_MS) + 1;

        String member = group.get((start + step) % group.size());
        return member.equals(entry.getItemId()) ? own : groupIcon(member);
    }

    private void drawCell(EditorPainter painter, int cell, int x, int y, int hovered) {

        int size = EditorLayout.CELL_SIZE;
        if (!pickerOpen && shown.get(cell) == session.index()) painter.fill(x, y, x + size, y + size, COLOR_SELECTED);
        else if (cell == hovered) painter.fill(x, y, x + size, y + size, COLOR_HOVERED);

        ItemStack stack = stackAt(cell);
        List<String> group = groupOf(cell);
        if (!group.isEmpty()) stack = cycledIcon(entryOf(cell), group, stack, cell == hovered);

        if (stack.isEmpty()) {
            painter.centeredText(Component.literal("?"), x + size / 2, y + 5, COLOR_PLACEHOLDER);
        } else {
            painter.item(stack, x + 1, y + 1);
        }

        if (!group.isEmpty()) painter.fill(x + 1, y + size - 1, x + size - 1, y + size, COLOR_GROUP);

        if (!pickerOpen && !entryOf(cell).isEnabled()) {
            painter.overlayFill(x, y, x + size, y + size, COLOR_DISABLED_VEIL);
        }
    }
}
