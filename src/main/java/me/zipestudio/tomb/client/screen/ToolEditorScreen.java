package me.zipestudio.tomb.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import me.zipestudio.tomb.TOMBServer;
import me.zipestudio.tomb.client.TOMBClient;
import me.zipestudio.tomb.client.screen.editor.ActionRow;
import me.zipestudio.tomb.client.screen.editor.ColumnScroller;
import me.zipestudio.tomb.client.screen.editor.ListDropdown;
import me.zipestudio.tomb.client.screen.editor.EditorLayout;
import me.zipestudio.tomb.client.screen.editor.EditorLayout.Column;
import me.zipestudio.tomb.client.screen.editor.EditorLayout.Slot;
import me.zipestudio.tomb.client.screen.editor.EditorPainter;
import me.zipestudio.tomb.client.screen.editor.EditorSession;
import me.zipestudio.tomb.client.screen.editor.EditorWidgets;
import me.zipestudio.tomb.client.screen.editor.EntryGridPanel;
import me.zipestudio.tomb.client.screen.editor.EntryProperty;
import me.zipestudio.tomb.client.screen.editor.FloatSlider;
import me.zipestudio.tomb.client.screen.editor.ItemPickerPanel;
import me.zipestudio.tomb.client.screen.editor.PreviewPanel;
import me.zipestudio.tomb.client.screen.editor.ProfileSharePanel;
import me.zipestudio.tomb.config.ConfigHandler;
import me.zipestudio.tomb.config.ItemDiscriminator;
import me.zipestudio.tomb.config.ToolEntry;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
 *///?}
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class ToolEditorScreen extends Screen implements EditorWidgets.Host, ProfileSharePanel.Host {

    private static final int FLIP_WIDTH = 90;
    private static final int PICK_WIDTH = 30;
    private static final int COLOR_TITLE = 0xFFFFFFFF;
    private static final List<String> DISPLAY_VALUES = java.util.Arrays.stream(ItemDisplayContext.values())
            .map(ItemDisplayContext::getSerializedName)
            .toList();
    private static final long EXIT_CONFIRM_MS = 3000L;
    private static final int MIN_GRID_HEIGHT = 2 * EditorLayout.CELL_SIZE + 2;

    private final Screen parent;
    private final EditorSession session;
    private final EditorLayout layout = new EditorLayout();
    private final EditorWidgets widgets = new EditorWidgets(this);
    private final ListDropdown dropdown = new ListDropdown();
    private final ListDropdown scopeDropdown = new ListDropdown();
    private final EntryGridPanel grid;
    private final ActionRow actionRow;
    private EditorPainter painter;
    private PreviewPanel preview;
    private ProfileSharePanel profiles;
    private ItemPickerPanel picker;

    private Button displayButton;
    private Button scopeButton;
    private Button helpButton;
    private boolean merged;
    private long exitArmedUntil;

    private final ColumnScroller leftScroller = new ColumnScroller(layout, true);
    private final ColumnScroller rightScroller = new ColumnScroller(layout, false);
    private ColumnScroller collecting;

    public ToolEditorScreen(Screen parent) {
        super(TOMBServer.text("editor.title"));
        this.parent = parent;
        this.session = new EditorSession();
        this.grid = new EntryGridPanel(session);
        this.actionRow = new ActionRow(session, this::saveNow, this::onClose, this::cancelChanges);
    }

    public static ToolEditorScreen openWithImported(Screen parent, ToolEntry imported) {
        ToolEditorScreen screen = new ToolEditorScreen(parent);
        screen.addImported(imported);
        return screen;
    }

    public void addImported(ToolEntry imported) {
        this.merged = session.addImported(imported);
    }

    @Override
    protected void init() {
        if (painter == null) painter = new EditorPainter(this.minecraft, this.font);
        if (preview == null) preview = new PreviewPanel(this.minecraft);
        if (profiles == null) profiles = new ProfileSharePanel(this, this.minecraft, this.font);
        if (picker == null) picker = new ItemPickerPanel(this.minecraft);

        painter.clear();
        widgets.clear();
        profiles.clear();
        dropdown.close();
        scopeDropdown.close();

        displayButton = null;
        helpButton = null;
        leftScroller.reset();
        rightScroller.reset();
        collecting = null;

        layout.measure(this.width, this.height);
        layout.titleRules(painter, this.font, this.title);
        buildHelp();

        if (picker.isOpen()) {
            picker.build(layout, this.height, painter, this.font, widgets, this::addRenderableWidget, this::rebuildWidgets,
                    this::finishPicking, this::cancelPicking);
            return;
        }

        layout.columnFrames(painter);
        buildEntryColumn();
        buildPreview();
        buildPropertyColumn();
        buildBottomRow();

        if (leftScroller.clamp() | rightScroller.clamp()) {
            rebuildWidgets();
            return;
        }

        updatePreview();
    }

    private void place(AbstractWidget widget) {
        if (collecting == null) {
            addRenderableWidget(widget);
            return;
        }

        super.addWidget(widget);
        collecting.add(widget);
    }

    private boolean hiddenPartClicked(double mouseX, double mouseY) {
        if (inView(mouseY)) return false;

        for (var child : children()) {
            if (child.isMouseOver(mouseX, mouseY)) return leftScroller.owns(child) || rightScroller.owns(child);
        }

        return false;
    }

    private boolean inView(double mouseY) {
        return leftScroller.inView(mouseY);
    }

    private void buildHelp() {

        Slot slot = layout.helpButton();
        this.helpButton = Button.builder(TOMBServer.text("editor.help"), ignored -> {
                })
                .bounds(slot.x(), slot.y(), slot.width(), slot.height()).build();
        addRenderableWidget(EditorWidgets.tip(this.helpButton, TOMBServer.text("editor.help.tooltip"), 0));
    }

    private void buildEntryColumn() {

        collecting = leftScroller;
        leftScroller.begin(painter);

        boolean picking = grid.pickerOpen();
        Column column = layout.leftColumn(painter, leftScroller.scroll());
        if (picking) column.heading(TOMBServer.text("editor.section.picker"), true);
        else buildEntrySearch(column);

        int blockHeight = picking
                ? EditorLayout.ROW_HEIGHT
                : 7 * EditorLayout.ROW_HEIGHT + 4 * EditorLayout.ROW_GAP + 2 * (2 * EditorLayout.GROUP_GAP + 1);
        int buttonsTop = Math.max(layout.frameBottom - EditorLayout.FRAME_PAD - blockHeight,
                column.cursorY() + MIN_GRID_HEIGHT + EditorLayout.GROUP_GAP);

        grid.layout(layout, column.cursorY(), buttonsTop, painter);
        column.moveTo(buttonsTop);

        if (picking) {
            widgets.button(column.full(), "editor.picker.cancel", this::closePicker);
        } else {
            buildEntryButtons(column);
        }

        leftScroller.end(column, painter);
        collecting = null;
    }

    private void buildEntrySearch(Column column) {

        Slot slot = column.full(EditorLayout.OVERLAY_HEIGHT);
        EditBox search = new EditBox(this.font, slot.x(), slot.y(), slot.width(), slot.height(),
                TOMBServer.text("editor.items.search"));
        search.setMaxLength(128);
        search.setValue(grid.query());
        search.setResponder(grid::search);

        widgets.hint(search, this.font, "editor.entries.search.hint");
        place(search);
    }

    private void buildEntryButtons(Column column) {

        widgets.button(column.full(), "editor.add_item", this::openPicker);
        widgets.button(column.full(), "editor.add_empty", this::addEmpty);

        column.divider();
        Slot enabledSlot = column.full();
        if (session.selected() != null) widgets.flag(enabledSlot, EntryProperty.ENABLED);

        widgets.button(column.full(), "editor.reset_all", this::resetEntry);
        widgets.button(column.full(), "editor.delete", this::removeSelected);

        column.divider();
        profiles.build(column, this::place, widgets);
    }

    private void buildPreview() {
        preview.layout(layout);
        preview.buildControls(session.selected(), this::addRenderableWidget, this::updatePreview);
    }

    private void buildPropertyColumn() {

        ToolEntry entry = session.selected();
        if (entry == null) return;

        collecting = rightScroller;
        rightScroller.begin(painter);

        Column column = layout.rightColumn(painter, rightScroller.scroll());
        buildProperties(column, entry);

        rightScroller.end(column, painter);
        collecting = null;
    }

    private void buildProperties(Column column, ToolEntry entry) {

        column.heading(TOMBServer.text("editor.section.item"));
        Slot[] idRow = column.split(column.width() - EditorLayout.GAP - PICK_WIDTH);
        Slot idSlot = idRow[0];
        EditBox idBox = new EditBox(this.font, idSlot.x(), idSlot.y(), idSlot.width(), idSlot.height(),
                TOMBServer.text("editor.item_id"));
        idBox.setMaxLength(256);
        idBox.setValue(entry.getItemId());

        widgets.hint(idBox, this.font, "editor.item_id.hint");
        EditorWidgets.tip(idBox, TOMBServer.text("editor.item_id.tooltip"));

        idBox.setResponder(value -> {
            ToolEntry current = session.selected();
            if (current == null) return;

            current.setItemId(value);
            current.setComponents("");
            updatePreview();
        });
        place(idBox);
        buildPickButton(idRow[1], entry);

        buildScopeButton(column.full(), entry);

        column.heading(TOMBServer.text("editor.section.match"));
        Slot[] match = column.thirds(3);
        widgets.flag(match[0], EntryProperty.MATCH_NAME);
        widgets.flag(match[1], EntryProperty.MATCH_MODEL_DATA);
        widgets.flag(match[2], EntryProperty.MATCH_ITEM_MODEL, ItemDiscriminator.supportsItemModel());

        column.splitRule(layout.rightFrameLeft, layout.rightFrameRight);

        column.heading(TOMBServer.text("editor.section.rendering"));
        Slot displaySlot = column.full();
        this.displayButton = Button.builder(displayLabel(entry), ignored -> dropdown.toggle())
                .bounds(displaySlot.x(), displaySlot.y(), displaySlot.width(), displaySlot.height()).build();

        dropdown.layout(this.displayButton, this.height, DISPLAY_VALUES,
                ConfigHandler.parseDisplayContext(entry.getDisplayContext()).getSerializedName(), true,
                Component::literal, this::pickDisplay);

        widgets.register(this.displayButton, TOMBServer.text("editor.display.tooltip"),
                (from, to) -> to.setDisplayContext(from.getDisplayContext()),
                (from, to) -> Objects.equals(from.getDisplayContext(), to.getDisplayContext()), true);

        Slot[] renderRow = column.split(Math.max(40, column.width() - EditorLayout.GAP - FLIP_WIDTH));
        widgets.slider(renderRow[0], EntryProperty.SCALE);
        widgets.flag(renderRow[1], EntryProperty.FLIP);

        column.heading(TOMBServer.text("editor.section.rotation"));
        Slot[] rotation = column.thirds();
        widgets.slider(rotation[0], EntryProperty.ANGLE_X);
        widgets.slider(rotation[1], EntryProperty.ANGLE_Y);
        widgets.slider(rotation[2], EntryProperty.ANGLE_Z);

        column.heading(TOMBServer.text("editor.section.position"));
        Slot[] position = column.thirds();
        widgets.slider(position[0], EntryProperty.OFFSET_X);
        widgets.slider(position[1], EntryProperty.OFFSET_Y);
        widgets.slider(position[2], EntryProperty.OFFSET_Z);
    }

    private void buildPickButton(Slot slot, ToolEntry entry) {

        int count = ConfigHandler.itemList(entry.getScope()).size();
        Component label = Component.literal(count > 1 ? "≡ " + count : "≡");

        Button button = Button.builder(label, ignored -> openItemPicker())
                .bounds(slot.x(), slot.y(), slot.width(), slot.height()).build();

        place(EditorWidgets.tip(button, TOMBServer.text("editor.items.open.tooltip")));
    }

    private void buildScopeButton(Slot slot, ToolEntry entry) {

        String scope = entry.getScope();
        boolean picked = ConfigHandler.isItemList(scope);

        List<String> options = ConfigHandler.scopeOptions(entry);
        String current = options.contains(scope) ? scope : "";

        this.scopeButton = Button.builder(scopeButtonLabel(picked ? scope : current), ignored -> scopeDropdown.toggle())
                .bounds(slot.x(), slot.y(), slot.width(), slot.height()).build();
        this.scopeButton.active = !picked;

        scopeDropdown.layout(this.scopeButton, this.height, options, current, true,
                ToolEditorScreen::scopeLabel, this::pickScope);

        MutableComponent tooltip = TOMBServer.text("editor.apply_to_similar.tooltip");
        if (picked) tooltip.append(Component.literal("\n")).append(TOMBServer.text("editor.apply_to_similar.picked"));

        widgets.register(this.scopeButton, tooltip,
                (from, to) -> to.setScope(from.getScope()),
                (from, to) -> Objects.equals(from.getScope(), to.getScope()), true);
    }

    private void pickDisplay(String value) {
        ToolEntry current = session.selected();
        if (current == null) return;

        current.setDisplayContext(value);
        displayButton.setMessage(displayLabel(current));
        updatePreview();
    }

    private void pickScope(String value) {
        ToolEntry current = session.selected();
        if (current == null) return;

        current.setScope(value);
        rebuildWidgets();
    }

    private void openItemPicker() {
        ToolEntry current = session.selected();
        if (current == null) return;

        dropdown.close();
        scopeDropdown.close();
        picker.open(current);
        rebuildWidgets();
    }

    private void finishPicking() {

        ToolEntry current = session.selected();
        if (current != null) applyPicked(current, picker.result());

        picker.close();
        rebuildWidgets();
    }

    private void applyPicked(ToolEntry entry, String result) {

        List<String> members = ConfigHandler.itemList(result);
        List<String> before = ConfigHandler.itemList(entry.getScope());

        boolean modelData = false;
        for (String member : members) {
            if (!before.contains(member)) modelData |= ItemDiscriminator.hasModelData(picker.stackFor(member));
        }

        Set<String> picked = new LinkedHashSet<>(members);
        if (!members.isEmpty() && ConfigHandler.stackOf(entry.getItemId()).isEmpty()) {
            session.assignItem(entry, picker.stackFor(members.get(0)));
            picked.remove(members.get(0));

            Set<String> anchored = new LinkedHashSet<>();
            anchored.add(entry.getItemId());
            anchored.addAll(picked);
            picked = anchored;
        }

        if (modelData) entry.setMatchModelData(true);
        if (picked.size() > 1) entry.setScope(ConfigHandler.itemListScope(picked));
        else if (ConfigHandler.isItemList(entry.getScope())) entry.setScope("");
    }

    private void cancelPicking() {
        picker.close();
        rebuildWidgets();
    }

    private static Component displayLabel(ToolEntry entry) {
        return TOMBServer.text("editor.display").append(Component.literal(": "
                + ConfigHandler.parseDisplayContext(entry.getDisplayContext()).getSerializedName()));
    }

    private static Component scopeButtonLabel(String scope) {
        return TOMBServer.text("editor.apply_to_similar").append(Component.literal(": "))
                .append(scopeLabel(scope));
    }

    private static Component scopeLabel(String scope) {
        if (scope.isEmpty()) return TOMBServer.text("editor.scope.item");
        if (scope.equals(ConfigHandler.SCOPE_SIMILAR)) return TOMBServer.text("editor.scope.similar");

        if (ConfigHandler.isItemList(scope)) {
            return TOMBServer.text("editor.scope.items", ConfigHandler.itemList(scope).size());
        }

        return Component.literal(scope);
    }

    private void buildBottomRow() {
        widgets.button(new Slot(layout.leftFrameLeft, layout.bottomRowY,
                        layout.leftFrameRight - layout.leftFrameLeft, EditorLayout.ROW_HEIGHT),
                "editor.settings", () -> TOMBClient.setScreen(new ModSettingsScreen(this, session::saveGlobals)));

        actionRow.build(layout, this::addRenderableWidget);
        refreshShare();
    }

    @Override
    public ToolEntry selected() {
        return session.selected();
    }

    @Override
    public ToolEntry savedReference() {
        return session.savedOrDefaults(session.selected());
    }

    @Override
    public ToolEntry defaultsReference() {
        return session.defaultsFor(session.selected());
    }

    @Override
    public void previewChanged() {
        updatePreview();
    }

    @Override
    public void addWidget(AbstractWidget widget) {
        place(widget);
    }

    @Override
    public void rebuild() {
        rebuildWidgets();
    }

    @Override
    public void notice(Component message) {
        TOMBClient.toast(TOMBServer.text("name"), message);
    }

    @Override
    public void applyProfileAsEntry(ToolEntry profile) {
        addImported(profile);
        notice(merged ? TOMBServer.text("editor.paste.merged") : TOMBServer.text("editor.paste.added"));
    }

    @Override
    public void applyProfileSettings(ToolEntry profile) {
        ToolEntry current = session.selected();
        if (current == null) return;

        EntryProperty.copyLook(profile, current);
        updatePreview();
        notice(TOMBServer.text("editor.paste.applied"));
    }

    private void openPicker() {
        dropdown.close();
        grid.openPicker(this.minecraft);
        rebuildWidgets();
    }

    private void closePicker() {
        grid.closePicker();
        rebuildWidgets();
    }

    private void addEmpty() {
        session.addEmpty();
        rebuildWidgets();
    }

    private void removeSelected() {
        session.removeSelected();
        rebuildWidgets();
    }

    private void resetEntry() {
        widgets.resetEntry();
        rebuildWidgets();
    }

    private void saveNow() {
        session.save();
        notice(TOMBServer.text("editor.saved"));
        refreshActionRow();
    }

    private void cancelChanges() {
        session.cancel();
        notice(TOMBServer.text("editor.cancel_changes.done"));
        rebuildWidgets();
    }

    private void updatePreview() {
        if (minecraft == null || minecraft.player == null) return;

        ToolEntry entry = session.selected();
        if (entry == null) {
            TOMBClient.PREVIEW_PLAYER = null;
            TOMBClient.PREVIEW_STACK = ItemStack.EMPTY;
            TOMBClient.PREVIEW_ENTRY = null;
            return;
        }

        TOMBClient.PREVIEW_ENTRY = entry;
        TOMBClient.PREVIEW_PLAYER = preview.previewUuid();
        TOMBClient.PREVIEW_STACK = ConfigHandler.buildStack(entry, preview.shownItem(entry));
    }

    private void refreshActionRow() {
        if (actionRow.refresh()) refreshShare();
    }

    private void refreshShare() {
        profiles.refreshShare(session.dirty(), session.selected() != null);
    }

    @Override
    public void tick() {
        super.tick();
        refreshActionRow();
        profiles.tick();
    }

    private boolean handleClick(double mouseX, double mouseY, int button) {

        setFocused(null);
        profiles.dismissIfClickedAway(mouseX, mouseY);

        if (dropdown.mouseClicked(mouseX, mouseY, button)) return true;
        if (scopeDropdown.mouseClicked(mouseX, mouseY, button)) return true;
        if (helpButton != null && helpButton.isMouseOver(mouseX, mouseY)) return true;
        if (picker.isOpen()) return picker.mouseClicked(mouseX, mouseY, button);

        leftScroller.stopDrag();
        rightScroller.stopDrag();
        if (button == InputConstants.MOUSE_BUTTON_LEFT && startScrollbarDrag(mouseX, mouseY)) return true;
        if (hiddenPartClicked(mouseX, mouseY)) return true;

        if (inView(mouseY)) switch (grid.mousePressed(mouseX, mouseY, button)) {
            case HANDLED -> {
                return true;
            }
            case REBUILD -> {
                rebuildWidgets();
                return true;
            }
            default -> {
            }
        }

        if (button == InputConstants.MOUSE_BUTTON_RIGHT && preview.overModel(mouseX, mouseY)) {
            preview.resetCamera();
            return true;
        }

        if (actionRow.handleClick(mouseX, mouseY, button)) return true;

        if (button == InputConstants.MOUSE_BUTTON_RIGHT && inView(mouseY) && widgets.restoreSaved(mouseX, mouseY)) {
            rebuildWidgets();
            return true;
        }

        return false;
    }

    private boolean handleScroll(double mouseX, double mouseY, double scrollY) {
        if (dropdown.open()) return dropdown.mouseScrolled(mouseX, mouseY, scrollY);
        if (scopeDropdown.open()) return scopeDropdown.mouseScrolled(mouseX, mouseY, scrollY);
        if (picker.isOpen()) return picker.mouseScrolled(mouseX, mouseY, scrollY);

        if (inView(mouseY) && grid.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        if (preview.mouseScrolled(mouseX, mouseY, scrollY)) return true;
        if (inView(mouseY) && widgets.nudgeSlider(mouseX, mouseY, scrollY)) return true;

        ColumnScroller scroller = scrollerAt(mouseX, mouseY);
        if (scroller == null) return false;

        if (scroller.scrollBy(scrollY)) rebuildWidgets();
        return true;
    }

    private ColumnScroller scrollerAt(double mouseX, double mouseY) {
        if (leftScroller.over(mouseX, mouseY)) return leftScroller;
        if (rightScroller.over(mouseX, mouseY)) return rightScroller;

        return null;
    }

    private boolean startScrollbarDrag(double mouseX, double mouseY) {

        ColumnScroller scroller = scrollerAt(mouseX, mouseY);
        if (scroller == null || !scroller.startDrag(mouseX, mouseY)) return false;

        if (scroller.drag(mouseY)) rebuildWidgets();
        return true;
    }

    private boolean handleDrag(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (picker.isOpen()) return picker.mouseDragged(mouseX, mouseY, button);

        if (button == InputConstants.MOUSE_BUTTON_LEFT && (leftScroller.dragging() || rightScroller.dragging())) {
            if (leftScroller.drag(mouseY) | rightScroller.drag(mouseY)) rebuildWidgets();
            return true;
        }

        if (grid.mouseDragged(mouseX, mouseY, button)) return true;
        return button == InputConstants.MOUSE_BUTTON_LEFT && preview.mouseDragged(mouseX, mouseY, dragX, dragY);
    }

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (handleClick(event.x(), event.y(), event.button())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (handleDrag(event.x(), event.y(), event.button(), dx, dy)) return true;
        return super.mouseDragged(event, dx, dy);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (handleClick(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (handleDrag(mouseX, mouseY, button, dragX, dragY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }
    *///?}

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (handleScroll(x, y, scrollY)) return true;
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (handleScroll(mouseX, mouseY, delta)) return true;
        return super.mouseScrolled(mouseX, mouseY, delta);
    }
    *///?}

    private boolean hoverBlocked(int mouseX, int mouseY) {
        return dropdown.over(mouseX, mouseY) || scopeDropdown.over(mouseX, mouseY)
                || (picker != null && picker.dropdownOver(mouseX, mouseY))
                || (isDragging() && getFocused() instanceof FloatSlider);
    }

    private void drawForeground(int mouseX, int mouseY, int hoverX, int hoverY) {

        painter.centeredText(this.title, layout.titleCenterX(), layout.titleY(), COLOR_TITLE);
        if (picker.isOpen()) {
            drawPickerForeground(mouseX, mouseY, hoverX, hoverY);
            return;
        }

        preview.drawGlass(painter);
        painter.drawRules();
        painter.drawHeadings();
        widgets.drawHints(painter, this.font);

        painter.scissorOn(layout.leftFrameLeft, layout.viewTop(), layout.leftFrameRight, layout.viewBottom());
        int hoveredCell = grid.render(painter, hoverX, inView(hoverY) ? hoverY : -1);
        painter.scissorOff();

        preview.render(painter);
        painter.drawFrames();
        if (preview.unavailable()) preview.drawNotice(painter);

        leftScroller.drawBar(painter, mouseX, mouseY);
        rightScroller.drawBar(painter, mouseX, mouseY);

        dropdown.render(painter, mouseX, mouseY);
        scopeDropdown.render(painter, mouseX, mouseY);

        if (hoveredCell >= 0) {
            grid.drawTooltip(painter, hoveredCell, mouseX, mouseY);
        }
    }

    private void drawPickerForeground(int mouseX, int mouseY, int hoverX, int hoverY) {

        painter.drawRules();
        widgets.drawHints(painter, this.font);

        int hoveredItem = picker.render(painter, hoverX, hoverY);
        painter.drawFrames();
        picker.renderDropdown(painter, mouseX, mouseY);

        if (hoveredItem >= 0) {
            picker.drawTooltip(painter, hoveredItem, mouseX, mouseY);
        }
    }

    //? if >=26.1 {
    //? if >=26.4 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
    //?} else {
    /*@Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
    *///?}
        boolean blocked = hoverBlocked(mouseX, mouseY);
        int hoverX = blocked ? -1 : mouseX;
        int hoverY = blocked ? -1 : mouseY;

        painter.target(graphics);
        painter.drawBackdrops();
        //? if >=26.4 {
        if (blocked) graphics.extractWithoutMouse(() -> super.extractRenderState(graphics));
        else super.extractRenderState(graphics);
        //?} else {
        /*super.extractRenderState(graphics, hoverX, hoverY, a);
        *///?}
        painter.target(graphics);

        //? if >=26.4 {
        if (inView(hoverY)) drawColumns(graphics);
        else graphics.extractWithoutMouse(() -> drawColumns(graphics));
        //?} else {
        /*int columnHoverY = inView(hoverY) ? hoverY : -1;
        leftScroller.drawWidgets(painter, widget -> widget.extractRenderState(graphics, hoverX, columnHoverY, a));
        rightScroller.drawWidgets(painter, widget -> widget.extractRenderState(graphics, hoverX, columnHoverY, a));
        *///?}

        drawForeground(mouseX, mouseY, hoverX, hoverY);
    }

    //? if >=26.4 {
    private void drawColumns(GuiGraphicsExtractor graphics) {
        leftScroller.drawWidgets(painter, widget -> widget.extractRenderState(graphics));
        rightScroller.drawWidgets(painter, widget -> widget.extractRenderState(graphics));
    }
    //?}
    //?} else {
    /*@Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        boolean blocked = hoverBlocked(mouseX, mouseY);
        int hoverX = blocked ? -1 : mouseX;
        int hoverY = blocked ? -1 : mouseY;

        painter.target(guiGraphics);
        //? if <1.21 {
        /^renderBackground(guiGraphics);
        ^///?}
        super.render(guiGraphics, hoverX, hoverY, partialTick);
        painter.target(guiGraphics);

        int columnHoverY = inView(hoverY) ? hoverY : -1;
        leftScroller.drawWidgets(painter, widget -> widget.render(guiGraphics, hoverX, columnHoverY, partialTick));
        rightScroller.drawWidgets(painter, widget -> widget.render(guiGraphics, hoverX, columnHoverY, partialTick));

        drawForeground(mouseX, mouseY, hoverX, hoverY);
    }

    //? if >=1.21 {
    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        painter.target(guiGraphics);
        painter.drawBackdrops();
    }
    //?} else {
    /^@Override
    public void renderBackground(GuiGraphics guiGraphics) {
        super.renderBackground(guiGraphics);
        painter.target(guiGraphics);
        painter.drawBackdrops();
    }
    ^///?}
    *///?}

    @Override
    public void onClose() {
        if (picker != null && picker.isOpen()) {
            cancelPicking();
            return;
        }

        if (session.dirty() && System.currentTimeMillis() >= exitArmedUntil) {
            exitArmedUntil = System.currentTimeMillis() + EXIT_CONFIRM_MS;
            notice(TOMBServer.text("editor.exit.unsaved"));
            return;
        }
        exitArmedUntil = 0L;
        session.discardUnsaved();
        if (minecraft != null) TOMBClient.setScreen(parent);
        else super.onClose();
    }

    @Override
    public void removed() {
        TOMBClient.PREVIEW_PLAYER = null;
        TOMBClient.PREVIEW_STACK = ItemStack.EMPTY;
        TOMBClient.PREVIEW_ENTRY = null;
        TOMBClient.PREVIEW_DUMMY = null;
        if (preview != null) preview.forget();
    }
}