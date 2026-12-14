package me.zipestudio.tomb.config;

import net.minecraft.client.Minecraft;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
//?}
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ConfigHandler {

    private static final LeafyConfig leafyConfig = LeafyConfig.getInstance();

    private static final String SKILLET_ID = "farmersdelight:skillet";

    public static boolean isCurrentItem(ItemStack stack) {

        Item item = stack.getItem();

        Optional<ToolEntry> entry = getToolEntry(stack);
        if (entry.isPresent()) {
            return entry.get().isEnabled();
        }

        if (stack.is(ItemTags.SWORDS) ||
                stack.is(ItemTags.AXES) ||
                stack.is(ItemTags.HOES) ||
                stack.is(ItemTags.PICKAXES) ||
                stack.is(ItemTags.SHOVELS)) {
            return true;
        }

        //? if >=1.21.11 {
        if (stack.is(ItemTags.SPEARS)) {
            return true;
        }
        //?}

        if (isMace(item) ||
                item instanceof ShieldItem ||
                item instanceof TridentItem ||
                item instanceof ProjectileWeaponItem ||
                item instanceof BowItem ||
                item instanceof CrossbowItem ||
                item instanceof FishingRodItem ||
                isSkillet(item)
        ) {
            return true;
        }

        return isTool(stack);
    }

    public static final String SCOPE_SIMILAR = "similar";
    public static final String SCOPE_ITEMS = "@";

    public static boolean isItemList(String scope) {
        return scope != null && scope.startsWith(SCOPE_ITEMS);
    }

    public static List<String> itemList(String scope) {
        if (!isItemList(scope) || scope.length() == SCOPE_ITEMS.length()) return List.of();
        return List.of(scope.substring(SCOPE_ITEMS.length()).split(","));
    }

    public static String itemListScope(Collection<String> ids) {
        return ids.isEmpty() ? "" : SCOPE_ITEMS + String.join(",", ids);
    }

    public static final String MEMBER_DATA = "~";
    private static final Map<String, String> MEMBER_CACHE = new HashMap<>();

    public static String member(String id, String data) {
        byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
        return id + MEMBER_DATA + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String memberId(String member) {
        int at = member.indexOf(MEMBER_DATA);
        return at < 0 ? member : member.substring(0, at);
    }

    public static String memberData(String member) {
        int at = member.indexOf(MEMBER_DATA);
        if (at < 0) return "";

        return MEMBER_CACHE.computeIfAbsent(member, key -> {
            try {
                return new String(Base64.getUrlDecoder().decode(key.substring(at + 1)), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                return "";
            }
        });
    }

    public static boolean inItemList(ItemStack stack, ToolEntry entry) {

        Identifier stackId = getIdentifierFromItem(stack.getItem());
        if (stackId == null) return false;

        String id = stackId.toString();
        for (String member : itemList(entry.getScope())) {
            if (!memberId(member).equals(id)) continue;

            boolean anchor = member.equals(entry.getItemId());
            if (anchor ? componentsMatch(stack, entry) : ItemDiscriminator.matches(stack, memberData(member), entry)) {
                return true;
            }
        }

        return false;
    }

    public static List<String> scopeOptions(ToolEntry entry) {

        String current = entry.getScope();

        List<String> options = new ArrayList<>();
        options.add("");
        options.add(SCOPE_SIMILAR);

        ItemStack stack = buildStack(entry);
        if (!stack.isEmpty()) {
            Identifier id = getIdentifierFromItem(stack.getItem());
            if (id != null) options.add(id.getNamespace() + ":*");

            BuiltInRegistries.ITEM.wrapAsHolder(stack.getItem()).tags()
                    .map(tag -> "#" + tagId(tag))
                    .filter(tag -> tag.length() > 1 && !tag.contains(":enchantable/"))
                    .sorted()
                    .forEach(options::add);
        }

        if (!current.isEmpty() && !isItemList(current) && !options.contains(current)) options.add(current);

        return options;
    }

    private static Method tagIdAccessor;

    private static String tagId(TagKey<Item> tag) {
        try {
            if (tagIdAccessor == null) {
                for (Method candidate : TagKey.class.getMethods()) {
                    if (candidate.getParameterCount() == 0 && candidate.getReturnType() == Identifier.class) {
                        tagIdAccessor = candidate;
                        break;
                    }
                }
            }

            return tagIdAccessor == null ? "" : String.valueOf(tagIdAccessor.invoke(tag));
        } catch (Throwable unreadable) {
            return "";
        }
    }

    public static boolean inScope(ItemStack stack, Identifier anchorId, String scope) {

        if (scope.startsWith("#")) {
            Identifier tagId = Identifier.tryParse(scope.substring(1));
            return tagId != null && stack.is(TagKey.create(Registries.ITEM, tagId));
        }

        if (scope.endsWith(":*")) {
            Identifier stackId = getIdentifierFromItem(stack.getItem());
            return stackId != null && stackId.getNamespace().equals(scope.substring(0, scope.length() - 2));
        }

        if (scope.equals(SCOPE_SIMILAR)) {
            Item anchor = itemOf(anchorId);
            if (anchor == null) return false;

            String category = detectCategory(anchor.getDefaultInstance());
            if (!category.isEmpty()) return matchesType(stack, category);

            return sharesModdedClass(anchor, stack.getItem());
        }

        return anchorId.equals(getIdentifierFromItem(stack.getItem()));
    }

    private static boolean sharesModdedClass(Item anchor, Item other) {
        Class<?> type = anchor.getClass();
        if (type.getName().startsWith("net.minecraft.")) return false;
        return type.equals(other.getClass());
    }

    public static ItemStack stackOf(String member) {
        Identifier parsed = Identifier.tryParse(memberId(member));
        if (parsed == null) return ItemStack.EMPTY;

        Item item = itemOf(parsed);
        if (item == null) return ItemStack.EMPTY;

        ItemStack stack = new ItemStack(item);
        if (!stack.isEmpty()) ItemDiscriminator.applyData(stack, memberData(member));
        return stack;
    }

    private static Item itemOf(Identifier id) {
        //? if >=1.21.2 {
        return BuiltInRegistries.ITEM.getValue(id);
        //?} else {
        /*return BuiltInRegistries.ITEM.get(id);
        *///?}
    }

    private static boolean isSkillet(Item item) {
        return isItemEqualsId(item, SKILLET_ID);
    }

    private static boolean isTool(ItemStack stack) {
        //? if >=1.20.5 {
        return stack.get(DataComponents.TOOL) != null;
        //?} else {
        /*Item item = stack.getItem();
        return item instanceof TieredItem || item instanceof ShearsItem;
        *///?}
    }

    public static final List<String> MATCH_TYPES = List.of(
            "swords", "axes", "pickaxes", "shovels", "hoes",
            "tridents", "shields", "bows", "crossbows", "fishing_rods", "maces", "bundles");

    public static Optional<ToolEntry> getToolEntry(ItemStack stack) {

        ToolEntry previewEntry = me.zipestudio.tomb.client.TOMBClient.PREVIEW_ENTRY;
        if (previewEntry != null && stack == me.zipestudio.tomb.client.TOMBClient.PREVIEW_STACK) {
            return Optional.of(previewEntry);
        }

        List<ToolEntry> tools = leafyConfig.getTools();
        for (ToolEntry e : tools) if (exact(e) && discriminates(e) && e.matches(stack)) return Optional.of(e);
        for (ToolEntry e : tools) if (exact(e) && !discriminates(e) && e.matches(stack)) return Optional.of(e);
        for (ToolEntry e : tools) if (!exact(e) && discriminates(e) && e.matches(stack)) return Optional.of(e);
        for (ToolEntry e : tools) if (!exact(e) && !discriminates(e) && e.matches(stack)) return Optional.of(e);

        return Optional.empty();
    }

    private static boolean exact(ToolEntry entry) {
        return entry.getScope().isEmpty() || isItemList(entry.getScope());
    }

    public static String detectCategory(ItemStack stack) {
        for (String type : MATCH_TYPES) if (matchesType(stack, type)) return type;
        return "";
    }

    private static boolean isMace(Item item) {
        //? if >=1.21 {
        return item instanceof MaceItem;
        //?} else {
        /*return false;
        *///?}
    }

    public static boolean matchesType(ItemStack stack, String type) {
        Item item = stack.getItem();
        return switch (type) {
            case "swords" -> stack.is(ItemTags.SWORDS);
            case "axes" -> stack.is(ItemTags.AXES);
            case "pickaxes" -> stack.is(ItemTags.PICKAXES);
            case "shovels" -> stack.is(ItemTags.SHOVELS);
            case "hoes" -> stack.is(ItemTags.HOES);
            case "tridents" -> item instanceof TridentItem;
            case "shields" -> item instanceof ShieldItem;
            case "bows" -> item instanceof BowItem;
            case "crossbows" -> item instanceof CrossbowItem;
            case "fishing_rods" -> item instanceof FishingRodItem;
            case "maces" -> isMace(item);
            //? if >=1.21.4 {
            case "bundles" -> stack.is(ItemTags.BUNDLES);
            //?} else {
            /*case "bundles" -> false;
            *///?}
            default -> false;
        };
    }

    public static boolean componentsMatch(ItemStack stack, ToolEntry entry) {
        return ItemDiscriminator.matches(stack, entry);
    }

    public static boolean discriminates(ToolEntry entry) {
        return ItemDiscriminator.discriminates(entry);
    }

    public static String selectedComponentsJson(ToolEntry entry) {
        return ItemDiscriminator.selectedJson(entry);
    }

    public static boolean sameDiscriminator(ToolEntry a, ToolEntry b) {
        return ItemDiscriminator.same(a, b);
    }

    public static void pruneComponents(ToolEntry entry) {
        String selected = ItemDiscriminator.selectedJson(entry);
        if (!selected.equals(entry.getComponents())) entry.setComponents(selected);
    }

    public static String encodeComponents(ItemStack stack) {
        return ItemDiscriminator.capture(stack);
    }

    public static ItemStack buildStack(ToolEntry entry, String member) {
        if (member.equals(entry.getItemId())) return buildStack(entry);

        ItemStack stack = stackOf(memberId(member));
        if (!stack.isEmpty()) ItemDiscriminator.applyTo(stack, memberData(member), entry);
        return stack;
    }

    public static ItemStack buildStack(ToolEntry entry) {
        Identifier id = Identifier.tryParse(entry.getItemId());
        if (id == null) return ItemStack.EMPTY;

        //? if >=1.21.2 {
        Item item = BuiltInRegistries.ITEM.getValue(id);
        //?} else {
        /*Item item = BuiltInRegistries.ITEM.get(id);
        *///?}

        ItemStack stack = new ItemStack(item);
        ItemDiscriminator.applyTo(stack, entry);
        return stack;
    }

    public static float getToolScale(ItemStack stack) {
        return getToolEntry(stack).map(ToolEntry::getScale).orElseGet(() -> defaultScale(stack.getItem()));
    }

    public static float defaultScale(Item item) {
        if (item instanceof ShieldItem) return 1.5f;
        if (item instanceof ShearsItem) return 0.85f;
        if (isSkillet(item)) return 1.2F;
        return 1.0f;
    }

    public static ItemDisplayContext getDisplayContext(ItemStack stack) {
        return getToolEntry(stack).map(ToolEntry::getDisplayContext).map(ConfigHandler::parseDisplayContext)
                .orElseGet(() -> defaultDisplayContext(stack.getItem()));
    }

    public static ItemDisplayContext defaultDisplayContext(Item item) {
        if (item instanceof TridentItem) return ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        //? if >=1.21.11 {
        if (item.getDefaultInstance().is(ItemTags.SPEARS))
            return ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        //?}
        return ItemDisplayContext.FIXED;
    }

    public static boolean shouldFlip(ItemStack stack) {
        return getToolEntry(stack).map(ToolEntry::isFlip).orElseGet(() -> defaultFlip(stack.getItem()));
    }

    public static boolean defaultFlip(Item item) {
        if (item instanceof ShieldItem) return true;
        if (isSkillet(item)) return true;
        //? if >=1.21.11 {
        if (item.getDefaultInstance().is(ItemTags.SPEARS)) return true;
        //?}
        if (item instanceof TridentItem) return true;
        return false;
    }

    public static float getToolAngleZ(ItemStack stack) {
        return getToolEntry(stack).map(ToolEntry::getAngleZ).orElseGet(() -> defaultAngleZ(stack.getItem()));
    }

    public static float defaultAngleZ(Item item) {
        if (item instanceof ShieldItem) return 157.5F;
        if (item instanceof TridentItem) return -40f;
        if (item instanceof ProjectileWeaponItem) return 90f;
        if (item instanceof FishingRodItem) return 180f;
        if (isMace(item)) return 0f;
        if (isSkillet(item)) return 157.5F;
        //? if >=1.21.11 {
        if (item.getDefaultInstance().is(ItemTags.SPEARS)) return -40F;
        //?}
        return 0f;
    }

    public static float getToolAngleX(ItemStack stack) {
        return getToolEntry(stack).map(ToolEntry::getAngleX).orElse(0f);
    }

    public static float getToolAngleY(ItemStack stack) {
        return getToolEntry(stack).map(ToolEntry::getAngleY).orElse(0f);
    }

    public static float[] getToolOffset(ItemStack stack) {
        return getToolEntry(stack)
                .map(entry -> new float[]{entry.getOffsetX(), entry.getOffsetY(), entry.getOffsetZ()})
                .orElseGet(() -> defaultOffset(stack.getItem()));
    }

    public static float[] defaultOffset(Item item) {
        if (item instanceof ShearsItem) return new float[]{0, -0.1F, 0};
        if (item instanceof ShieldItem) return new float[]{0, 0, -0.94F / 16F};
        if (item instanceof TridentItem) return new float[]{0, -0.1F, 0.065F};
        if (isSkillet(item)) return new float[]{0, 0, -0.65F / 16F};
        //? if >=1.21.11 {
        if (item.getDefaultInstance().is(ItemTags.SPEARS)) return new float[]{0, 0.1F, 0F};
        //?}
        return new float[]{0f, 0f, 0f};
    }

    private static final Map<String, ItemDisplayContext> DISPLAY_CONTEXT_MAP = Arrays.stream(ItemDisplayContext.values())
            .collect(Collectors.toMap(
                    ctx -> ctx.getSerializedName().toLowerCase(Locale.ROOT),
                    Function.identity()
            ));

    public static ItemDisplayContext parseDisplayContext(String name) {
        if (name == null) return ItemDisplayContext.FIXED;
        return DISPLAY_CONTEXT_MAP.getOrDefault(name.toLowerCase(Locale.ROOT), ItemDisplayContext.FIXED);
    }

    private static Identifier getIdentifierFromItem(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static boolean isItemEqualsId(Item item, String id) {
        return getIdentifierFromItem(item).toString().equals(id);
    }

    public static boolean areStacksEqual(final ItemStack a, final ItemStack b) {
        if (a.isEmpty() || b.isEmpty() || a.getItem() != b.getItem()) return false;
        return ItemDiscriminator.sameIdentity(a, b);
    }

    public static boolean isModEnabled() {
        return leafyConfig.isEnableMod();
    }

    public static boolean shouldRenderWithCape() {
        return leafyConfig.isRenderWithCape();
    }

    public static boolean shouldRenderInFirstPerson() {
        return leafyConfig.isRenderInFirstPerson();
    }

    public static boolean shouldRenderOnOthers() {
        return leafyConfig.isRenderOnOthers();
    }

    public static boolean shouldRenderWithElytra() {
        return leafyConfig.isRenderWithElytra();
    }

}