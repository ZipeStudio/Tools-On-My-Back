package me.zipestudio.tomb.client.screen.editor;

import com.mojang.blaze3d.platform.InputConstants;
import me.zipestudio.tomb.TOMBServer;
import me.zipestudio.tomb.config.ConfigHandler;
import me.zipestudio.tomb.config.ItemDiscriminator;
import me.zipestudio.tomb.config.ToolEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

public final class ItemPickerPanel {

    public enum Tab {
        SELECTED("editor.items.tab.selected"),
        INVENTORY("editor.items.tab.inventory"),
        ALL("editor.items.tab.all"),
        MOD("editor.items.tab.mod");

        private final String key;

        Tab(String key) {
            this.key = key;
        }
    }

    private static final int COLOR_HOVERED = 0x33FFFFFF;
    private static final int COLOR_CHOSEN = 0x5533CC33;
    private static final int COLOR_CHOSEN_BORDER = 0xFF55FF55;
    private static final int COLOR_TRACK = 0x66000000;
    private static final int COLOR_THUMB = 0xFFA0A0A0;
    private static final int COLOR_EMPTY = 0xFFB0B0B0;
    private static final int COLOR_COUNT = 0xFFE0E0E0;
    private static final int COLOR_PLACEHOLDER = 0xFF808080;
    private static final int BUTTON_WIDTH = 70;

    private static List<String> allIds;

    private final Minecraft minecraft;
    private final ListDropdown modDropdown = new ListDropdown();
    private final Set<String> chosen = new LinkedHashSet<>();
    private final List<Cell> shown = new ArrayList<>();
    private final Map<String, ItemStack> pickedStacks = new HashMap<>();
    private final Map<String, ItemStack> icons = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();

    private boolean open;
    private String modId = Identifier.DEFAULT_NAMESPACE;
    private String anchorId = "";
    private ToolEntry anchorEntry;
    private Tab tab = Tab.SELECTED;
    private String query = "";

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

    private int countX;
    private int countY;

    public ItemPickerPanel(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    public boolean isOpen() {
        return open;
    }

    public void open(ToolEntry entry) {

        Identifier anchor = Identifier.tryParse(entry.getItemId() == null ? "" : entry.getItemId());
        modId = anchor == null ? Identifier.DEFAULT_NAMESPACE : anchor.getNamespace();
        anchorId = anchor == null || icon(anchor.toString()).isEmpty() ? "" : anchor.toString();
        anchorEntry = entry;

        chosen.clear();
        pickedStacks.clear();
        if (!anchorId.isEmpty()) chosen.add(anchorId);
        chosen.addAll(ConfigHandler.itemList(entry.getScope()));

        tab = Tab.SELECTED;
        query = "";
        scroll = 0;
        open = true;
    }

    public void close() {
        open = false;
        anchorEntry = null;
        chosen.clear();
        shown.clear();
        pickedStacks.clear();
    }

    public String result() {
        return ConfigHandler.itemListScope(chosen);
    }

    public ItemStack stackFor(String member) {
        ItemStack picked = pickedStacks.get(member);
        if (picked != null) return picked;

        return member.equals(anchorId) && anchorEntry != null ? ConfigHandler.buildStack(anchorEntry) : icon(member);
    }

    public void build(EditorLayout layout, int screenHeight, EditorPainter painter, Font font, EditorWidgets widgets,
                      Consumer<AbstractWidget> sink, Runnable rebuild, Runnable onDone, Runnable onCancel) {

        painter.panel(layout.leftFrameLeft, layout.frameTop, layout.rightFrameRight, layout.frameBottom);

        int x0 = layout.leftFrameLeft + EditorLayout.FRAME_PAD;
        int x1 = layout.rightFrameRight - EditorLayout.FRAME_PAD;
        int y = layout.frameTop + EditorLayout.FRAME_PAD;

        buildTabs(x0, x1, y, screenHeight, sink, rebuild);
        y += EditorLayout.ROW_HEIGHT + EditorLayout.ROW_GAP;

        buildSearch(x0, x1, y, font, widgets, sink);
        y += EditorLayout.ROW_HEIGHT + EditorLayout.GAP;

        layoutGrid(x0, x1, y, layout.frameBottom - EditorLayout.FRAME_PAD, painter);
        buildBottomRow(layout, sink, onDone, onCancel);

        refresh();
    }

    private void buildTabs(int x0, int x1, int y, int screenHeight, Consumer<AbstractWidget> sink, Runnable rebuild) {

        modDropdown.close();
        Button modButton = null;

        Tab[] tabs = Tab.values();
        int tabWidth = (x1 - x0 - (tabs.length - 1) * EditorLayout.GAP) / tabs.length;

        for (int i = 0; i < tabs.length; i++) {
            Tab target = tabs[i];
            boolean filter = target == Tab.MOD;

            int x = x0 + i * (tabWidth + EditorLayout.GAP);
            int width = i == tabs.length - 1 ? x1 - x : tabWidth;

            MutableComponent label = filter && tab == Tab.MOD
                    ? Component.literal(modId + ":*")
                    : TOMBServer.text(target.key);
            if (filter) label.append(" ▼");

            Button button = Button.builder(label, ignored -> {
                if (filter) {
                    modDropdown.toggle();
                    return;
                }
                tab = target;
                scroll = 0;
                rebuild.run();
            }).bounds(x, y, width, EditorLayout.ROW_HEIGHT).build();
            button.active = filter || target != tab;
            if (filter) modButton = button;

            sink.accept(EditorWidgets.tip(button, TOMBServer.text(target.key + ".tooltip")));
        }

        modDropdown.layout(modButton, screenHeight, mods(), modId, false, mod -> Component.literal(mod + ":*"), mod -> {
            modId = mod;
            tab = Tab.MOD;
            scroll = 0;
            rebuild.run();
        });
    }

    private void buildSearch(int x0, int x1, int y, Font font, EditorWidgets widgets, Consumer<AbstractWidget> sink) {

        EditBox search = new EditBox(font, x0, y, x1 - x0, EditorLayout.ROW_HEIGHT,
                TOMBServer.text("editor.items.search"));
        search.setMaxLength(128);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            scroll = 0;
            refresh();
        });

        widgets.hint(search, font, "editor.items.search.hint");
        sink.accept(search);
    }

    private void layoutGrid(int x0, int x1, int y, int maxBottom, EditorPainter painter) {

        this.left = x0;
        this.right = x1;
        this.top = y;

        int cellsWidth = right - left - 2 - EditorLayout.GRID_GUTTER;
        this.columns = Math.max(1, cellsWidth / EditorLayout.CELL_SIZE);
        this.rows = Math.max(1, (maxBottom - top - 2) / EditorLayout.CELL_SIZE);

        this.cellsLeft = left + 1 + (right - left - 2 - columns * EditorLayout.CELL_SIZE) / 2;
        this.cellsTop = top + 1;
        this.bottom = top + rows * EditorLayout.CELL_SIZE + 2;

        painter.frame(left, top, right, bottom);
    }

    private void buildBottomRow(EditorLayout layout, Consumer<AbstractWidget> sink, Runnable onDone, Runnable onCancel) {

        int rowY = layout.bottomRowY;
        int rowLeft = layout.leftFrameLeft;
        int rowRight = layout.rightFrameRight;

        sink.accept(button(rowLeft, rowY, "editor.items.all", () -> shown.forEach(this::tick)));
        sink.accept(button(rowLeft + BUTTON_WIDTH + EditorLayout.GAP, rowY, "editor.items.none",
                () -> shown.forEach(this::untick)));

        sink.accept(button(rowRight - 2 * BUTTON_WIDTH - EditorLayout.GAP, rowY, "editor.items.cancel", onCancel));
        sink.accept(button(rowRight - BUTTON_WIDTH, rowY, "editor.items.done", onDone));

        this.countX = (rowLeft + rowRight) / 2;
        this.countY = rowY + (EditorLayout.ROW_HEIGHT - 8) / 2;
    }

    private static Button button(int x, int y, String key, Runnable action) {
        Button button = Button.builder(TOMBServer.text(key), ignored -> action.run())
                .bounds(x, y, BUTTON_WIDTH, EditorLayout.ROW_HEIGHT).build();
        return EditorWidgets.tip(button, TOMBServer.text(key + ".tooltip"));
    }

    private void refresh() {

        shown.clear();
        String needle = query.trim().toLowerCase(Locale.ROOT);

        for (Cell cell : source()) {
            if (needle.isEmpty() || cell.itemId().contains(needle) || nameOf(cell).contains(needle)) shown.add(cell);
        }

        scroll = Mth.clamp(scroll, 0, Math.max(0, rowCount() - rows));
    }

    private List<Cell> source() {
        return switch (tab) {
            case SELECTED -> cells(chosen);
            case INVENTORY -> inventoryCells();
            case MOD -> cells(modIds());
            case ALL -> cells(allIds());
        };
    }

    private List<Cell> cells(Iterable<String> ids) {
        List<Cell> cells = new ArrayList<>();
        for (String id : ids) cells.add(new Cell(id, stackFor(id)));
        return cells;
    }

    private List<String> modIds() {
        String prefix = modId + ":";
        List<String> ids = new ArrayList<>();
        for (String id : allIds()) {
            if (id.startsWith(prefix)) ids.add(id);
        }
        return ids;
    }

    private List<Cell> inventoryCells() {

        List<Cell> cells = new ArrayList<>();
        for (ItemStack stack : EditorSession.inventoryStacks(minecraft)) {
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id != null) cells.add(new Cell(memberOf(stack, id.toString()), stack.copyWithCount(1)));
        }

        return cells;
    }

    private ItemStack anchorStack() {
        ItemStack stack = ConfigHandler.stackOf(anchorId);
        if (!stack.isEmpty()) ItemDiscriminator.applyData(stack, anchorEntry.getComponents());
        return stack;
    }

    private String memberOf(ItemStack stack, String id) {

        boolean anchor = id.equals(anchorId);
        if (anchor && ItemDiscriminator.sameIdentity(stack, anchorStack())) return id;

        String data = ItemDiscriminator.captureChanged(stack);
        return data.isEmpty() && !anchor ? id : ConfigHandler.member(id, data);
    }

    private static List<String> allIds() {
        if (allIds != null) return allIds;

        List<String> ids = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (new ItemStack(item).isEmpty()) continue;

            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id != null) ids.add(id.toString());
        }

        allIds = List.copyOf(ids);
        return allIds;
    }

    private List<String> mods() {

        Set<String> registered = new TreeSet<>();
        for (String id : allIds()) {
            registered.add(id.substring(0, id.indexOf(':')));
        }

        Set<String> namespaces = new LinkedHashSet<>();
        for (String member : chosen) {
            Identifier parsed = Identifier.tryParse(ConfigHandler.memberId(member));
            if (parsed != null && registered.contains(parsed.getNamespace())) namespaces.add(parsed.getNamespace());
        }

        namespaces.addAll(registered);
        return new ArrayList<>(namespaces);
    }

    private ItemStack icon(String id) {
        return icons.computeIfAbsent(id, ConfigHandler::stackOf);
    }

    private String nameOf(Cell cell) {
        if (tab == Tab.INVENTORY) return cell.stack().getHoverName().getString().toLowerCase(Locale.ROOT);

        return names.computeIfAbsent(cell.id(), key -> {
            ItemStack stack = icon(key);
            return stack.isEmpty() ? "" : stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        });
    }

    private void tick(Cell cell) {
        if (chosen.add(cell.id())) pickedStacks.put(cell.id(), cell.stack());
    }

    private void untick(Cell cell) {
        if (cell.id().equals(anchorId)) return;

        chosen.remove(cell.id());
        pickedStacks.remove(cell.id());
    }

    public boolean dropdownOver(double mouseX, double mouseY) {
        return modDropdown.over(mouseX, mouseY);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {

        draggingScrollbar = false;
        if (modDropdown.mouseClicked(mouseX, mouseY, button)) return true;

        if (!open || !over(mouseX, mouseY)) return false;
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return true;

        if (overScrollbar(mouseX, mouseY)) {
            draggingScrollbar = true;
            scrollFromMouse(mouseY);
            return true;
        }

        int cell = cellAt(mouseX, mouseY);
        if (cell < 0) return true;

        Cell picked = shown.get(cell);
        if (chosen.contains(picked.id())) untick(picked);
        else tick(picked);

        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button) {
        if (!draggingScrollbar || button != InputConstants.MOUSE_BUTTON_LEFT) return false;

        scrollFromMouse(mouseY);
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!open) return false;
        if (modDropdown.open()) return modDropdown.mouseScrolled(mouseX, mouseY, scrollY);
        if (!over(mouseX, mouseY)) return false;

        int max = Math.max(0, rowCount() - rows);
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, max);
        return true;
    }

    private boolean over(double mouseX, double mouseY) {
        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        return rowCount() > rows
                && mouseX >= cellsLeft + columns * EditorLayout.CELL_SIZE && mouseX < right
                && mouseY >= top && mouseY < bottom;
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

    private int cellAt(double mouseX, double mouseY) {

        int column = (int) Math.floor((mouseX - cellsLeft) / EditorLayout.CELL_SIZE);
        int row = (int) Math.floor((mouseY - cellsTop) / EditorLayout.CELL_SIZE);
        if (column < 0 || column >= columns || row < 0 || row >= rows) return -1;

        int cell = (scroll + row) * columns + column;
        return cell < shown.size() ? cell : -1;
    }

    private int rowCount() {
        return (shown.size() + columns - 1) / columns;
    }

    public void drawTooltip(EditorPainter painter, int cell, int mouseX, int mouseY) {

        Cell hovered = shown.get(cell);
        if (hovered.stack().isEmpty()) {
            painter.tooltip(Component.literal(hovered.itemId()).withStyle(ChatFormatting.GRAY), mouseX, mouseY);
            return;
        }

        List<Component> extra = hovered.id().equals(anchorId)
                ? List.of(TOMBServer.text("editor.items.anchor").withStyle(ChatFormatting.GRAY))
                : List.of();

        painter.itemTooltip(hovered.stack(), extra, mouseX, mouseY);
    }

    public void renderDropdown(EditorPainter painter, int mouseX, int mouseY) {
        modDropdown.render(painter, mouseX, mouseY);
    }

    public int render(EditorPainter painter, int mouseX, int mouseY) {

        painter.centeredText(TOMBServer.text("editor.items.count", chosen.size()), countX, countY, COLOR_COUNT);
        drawScrollbar(painter);

        if (shown.isEmpty()) {
            painter.centeredWrapped(TOMBServer.text("editor.items.empty"), left + 2, right - 2, top + 6, COLOR_EMPTY);
            return -1;
        }

        int hovered = over(mouseX, mouseY) ? cellAt(mouseX, mouseY) : -1;

        painter.scissorOn(left + 1, top + 1, right - 1, bottom - 1);
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int cell = (scroll + row) * columns + column;
                if (cell >= shown.size()) break;

                int x = cellsLeft + column * EditorLayout.CELL_SIZE;
                int y = cellsTop + row * EditorLayout.CELL_SIZE;
                drawCell(painter, shown.get(cell), x, y, cell == hovered);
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

    private void drawCell(EditorPainter painter, Cell cell, int x, int y, boolean hovered) {

        int size = EditorLayout.CELL_SIZE;
        boolean picked = chosen.contains(cell.id());

        if (picked) painter.fill(x, y, x + size, y + size, COLOR_CHOSEN);
        else if (hovered) painter.fill(x, y, x + size, y + size, COLOR_HOVERED);

        ItemStack stack = cell.stack();
        if (stack.isEmpty()) painter.centeredText(Component.literal("?"), x + size / 2, y + 5, COLOR_PLACEHOLDER);
        else painter.item(stack, x + 1, y + 1);

        if (picked) painter.drawBorder(x, y, x + size, y + size, COLOR_CHOSEN_BORDER);
    }

    private record Cell(String id, ItemStack stack) {

        String itemId() {
            return ConfigHandler.memberId(id);
        }
    }
}
