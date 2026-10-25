package me.zipestudio.tomb.config;

import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
//? if >=1.20.5 {
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.resources.RegistryOps;

//?} else {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
*///?}

public final class ItemDiscriminator {

    private ItemDiscriminator() {
    }

    public static boolean supportsItemModel() {
        //? if >=1.21.4 {
        return true;
        //?} else {
        /*return false;
        *///?}
    }

    //? if >=1.20.5 {

    private static final Map<String, DataComponentPatch> CACHE = new HashMap<>();

    public static boolean matches(ItemStack stack, ToolEntry entry) {
        return matches(stack, entry.getComponents(), entry);
    }

    public static boolean matches(ItemStack stack, String data, ToolEntry flags) {
        DataComponentPatch discriminator = stored(data);
        if (discriminator == null || discriminator.isEmpty()) return true;

        DataComponentPatch.SplitResult captured = discriminator.split();
        for (TypedDataComponent<?> component : captured.added()) {
            if (!selected(flags, component.type())) continue;
            if (!Objects.equals(component.value(), stack.get(component.type()))) return false;
        }

        for (DataComponentType<?> type : captured.removed()) {
            if (!selected(flags, type)) continue;
            if (stack.get(type) != null) return false;
        }

        return true;
    }

    public static boolean discriminates(ToolEntry entry) {
        return !selectedPatch(entry).isEmpty();
    }

    public static boolean same(ToolEntry a, ToolEntry b) {
        return registryAccess() == null
                ? a.effectiveComponents().equals(b.effectiveComponents())
                : selectedPatch(a).equals(selectedPatch(b));
    }

    public static String selectedJson(ToolEntry entry) {
        String stored = entry.getComponents();
        if (stored == null || stored.isEmpty()) return "";

        RegistryAccess registryAccess = registryAccess();
        if (registryAccess == null) return stored;

        DataComponentPatch patch = selectedPatch(entry);
        if (patch.isEmpty()) return "";

        try {
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            return DataComponentPatch.CODEC.encodeStart(ops, patch).result().map(JsonElement::toString).orElse(stored);
        } catch (Exception e) {
            return stored;
        }
    }

    public static String capture(ItemStack stack) {
        return capture(stack, false);
    }

    public static String captureChanged(ItemStack stack) {
        return capture(stack, true);
    }

    private static String capture(ItemStack stack, boolean changedOnly) {
        RegistryAccess registryAccess = registryAccess();
        if (registryAccess == null) return "";

        DataComponentPatch.Builder builder = DataComponentPatch.builder();
        copy(builder, stack, DataComponents.CUSTOM_MODEL_DATA, changedOnly);
        copy(builder, stack, DataComponents.CUSTOM_NAME, changedOnly);
        //? if >=1.21.4 {
        copy(builder, stack, DataComponents.ITEM_MODEL, changedOnly);
        //?}

        DataComponentPatch patch = builder.build();
        if (patch.isEmpty()) return "";

        try {
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            return DataComponentPatch.CODEC.encodeStart(ops, patch).result().map(JsonElement::toString).orElse("");
        } catch (Exception e) {
            return "";
        }
    }

    public static void applyTo(ItemStack stack, ToolEntry entry) {
        applyTo(stack, entry.getComponents(), entry);
    }

    public static void applyTo(ItemStack stack, String data, ToolEntry flags) {
        DataComponentPatch patch = selectedPatch(data, flags);
        if (!patch.isEmpty()) stack.applyComponents(patch);
    }

    public static void applyData(ItemStack stack, String data) {
        DataComponentPatch patch = stored(data);
        if (patch != null && !patch.isEmpty()) stack.applyComponents(patch);
    }

    public static boolean hasModelData(ItemStack stack) {
        return stack.get(DataComponents.CUSTOM_MODEL_DATA) != null;
    }

    public static boolean sameIdentity(ItemStack a, ItemStack b) {
        //? if >=1.21.4 {
        if (!Objects.equals(a.get(DataComponents.ITEM_MODEL), b.get(DataComponents.ITEM_MODEL))) return false;
        //?}

        return Objects.equals(a.get(DataComponents.CUSTOM_NAME), b.get(DataComponents.CUSTOM_NAME))
                && Objects.equals(a.get(DataComponents.CUSTOM_MODEL_DATA), b.get(DataComponents.CUSTOM_MODEL_DATA));
    }

    private static boolean selected(ToolEntry entry, DataComponentType<?> type) {
        if (type == DataComponents.CUSTOM_NAME) return entry.isMatchName();
        if (type == DataComponents.CUSTOM_MODEL_DATA) return entry.isMatchModelData();
        //? if >=1.21.4 {
        if (type == DataComponents.ITEM_MODEL) return entry.isMatchItemModel();
        //?}

        return false;
    }

    private static DataComponentPatch stored(String componentsJson) {
        if (componentsJson == null || componentsJson.isEmpty()) return null;

        RegistryAccess registryAccess = registryAccess();
        if (registryAccess == null) return null;

        return CACHE.computeIfAbsent(componentsJson, json -> decode(json, registryAccess));
    }

    private static DataComponentPatch selectedPatch(ToolEntry entry) {
        return selectedPatch(entry.getComponents(), entry);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static DataComponentPatch selectedPatch(String data, ToolEntry flags) {
        DataComponentPatch stored = stored(data);
        if (stored == null || stored.isEmpty()) return DataComponentPatch.EMPTY;

        DataComponentPatch.Builder builder = DataComponentPatch.builder();
        for (TypedDataComponent<?> component : stored.split().added()) {
            if (!selected(flags, component.type())) continue;
            builder.set((DataComponentType) component.type(), component.value());
        }

        return builder.build();
    }

    private static <T> void copy(DataComponentPatch.Builder builder, ItemStack stack, DataComponentType<T> type,
                                 boolean changedOnly) {
        T value = stack.get(type);
        if (value == null) return;
        if (changedOnly && value.equals(stack.getPrototype().get(type))) return;

        builder.set(type, value);
    }

    private static DataComponentPatch decode(String json, RegistryAccess registryAccess) {
        try {
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            return DataComponentPatch.CODEC.parse(ops, JsonParser.parseString(json)).result()
                    .orElse(DataComponentPatch.EMPTY);
        } catch (Exception e) {
            return DataComponentPatch.EMPTY;
        }
    }

    private static RegistryAccess registryAccess() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : level.registryAccess();
    }

    //?} else {

    /*private static final String CUSTOM_MODEL_DATA = "CustomModelData";

    private static final Map<String, CompoundTag> CACHE = new HashMap<>();

    public static boolean matches(ItemStack stack, ToolEntry entry) {
        return matches(stack, entry.getComponents(), entry);
    }

    public static boolean matches(ItemStack stack, String data, ToolEntry flags) {
        CompoundTag discriminator = stored(data);
        if (discriminator == null || discriminator.isEmpty()) return true;

        if (flags.isMatchName() && !Objects.equals(name(discriminator), name(stack.getTag()))) return false;
        return !flags.isMatchModelData()
                || Objects.equals(modelData(discriminator), modelData(stack.getTag()));
    }

    public static boolean discriminates(ToolEntry entry) {
        return !selectedTag(entry).isEmpty();
    }

    public static boolean same(ToolEntry a, ToolEntry b) {
        return selectedTag(a).equals(selectedTag(b));
    }

    public static String selectedJson(ToolEntry entry) {
        CompoundTag selected = selectedTag(entry);
        return selected.isEmpty() ? "" : selected.toString();
    }

    public static String capture(ItemStack stack) {

        CompoundTag out = new CompoundTag();

        String name = name(stack.getTag());
        if (name != null) {
            CompoundTag display = new CompoundTag();
            display.putString(ItemStack.TAG_DISPLAY_NAME, name);
            out.put(ItemStack.TAG_DISPLAY, display);
        }

        Integer modelData = modelData(stack.getTag());
        if (modelData != null) out.putInt(CUSTOM_MODEL_DATA, modelData);

        return out.isEmpty() ? "" : out.toString();
    }

    public static String captureChanged(ItemStack stack) {
        return capture(stack);
    }

    public static void applyTo(ItemStack stack, ToolEntry entry) {
        applyTo(stack, entry.getComponents(), entry);
    }

    public static void applyTo(ItemStack stack, String data, ToolEntry flags) {
        CompoundTag selected = selectedTag(data, flags);
        if (!selected.isEmpty()) stack.getOrCreateTag().merge(selected);
    }

    public static void applyData(ItemStack stack, String data) {
        CompoundTag tag = stored(data);
        if (tag != null && !tag.isEmpty()) stack.getOrCreateTag().merge(tag.copy());
    }

    public static boolean hasModelData(ItemStack stack) {
        return modelData(stack.getTag()) != null;
    }

    public static boolean sameIdentity(ItemStack a, ItemStack b) {
        return Objects.equals(name(a.getTag()), name(b.getTag()))
                && Objects.equals(modelData(a.getTag()), modelData(b.getTag()));
    }

    private static CompoundTag selectedTag(ToolEntry entry) {
        return selectedTag(entry.getComponents(), entry);
    }

    private static CompoundTag selectedTag(String data, ToolEntry flags) {

        CompoundTag stored = stored(data);
        CompoundTag out = new CompoundTag();
        if (stored == null || stored.isEmpty()) return out;

        if (flags.isMatchName()) {
            String name = name(stored);
            if (name != null) {
                CompoundTag display = new CompoundTag();
                display.putString(ItemStack.TAG_DISPLAY_NAME, name);
                out.put(ItemStack.TAG_DISPLAY, display);
            }
        }

        if (flags.isMatchModelData()) {
            Integer modelData = modelData(stored);
            if (modelData != null) out.putInt(CUSTOM_MODEL_DATA, modelData);
        }

        return out;
    }

    private static CompoundTag stored(String snbt) {
        if (snbt == null || snbt.isEmpty()) return null;

        return CACHE.computeIfAbsent(snbt, ItemDiscriminator::decode);
    }

    private static CompoundTag decode(String snbt) {
        try {
            return TagParser.parseTag(snbt);
        } catch (Exception e) {
            return new CompoundTag();
        }
    }

    private static String name(CompoundTag tag) {
        if (tag == null) return null;

        CompoundTag display = tag.getCompound(ItemStack.TAG_DISPLAY);
        return display.contains(ItemStack.TAG_DISPLAY_NAME, Tag.TAG_STRING)
                ? display.getString(ItemStack.TAG_DISPLAY_NAME)
                : null;
    }

    private static Integer modelData(CompoundTag tag) {
        if (tag == null) return null;

        return tag.contains(CUSTOM_MODEL_DATA, Tag.TAG_INT) ? tag.getInt(CUSTOM_MODEL_DATA) : null;
    }

    *///?}
}
