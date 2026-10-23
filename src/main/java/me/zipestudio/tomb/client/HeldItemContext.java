package me.zipestudio.tomb.client;

import me.zipestudio.tomb.config.ConfigHandler;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class HeldItemContext {

    public ItemStack droppedStack = ItemStack.EMPTY;
    public ItemStack activeMain = ItemStack.EMPTY;
    public ItemStack previousMain = ItemStack.EMPTY;
    public int dropCooldown = 0;

    public void tick(ItemStack main, ItemStack offhand) {

        if (dropCooldown > 0) {
            dropCooldown--;
        }

        if (dropCooldown > 0 && main.isEmpty()) {
            activeMain = main;
            return;
        }

        if (!droppedStack.isEmpty() && ConfigHandler.areStacksEqual(droppedStack, activeMain)) {
            activeMain = ItemStack.EMPTY;
            droppedStack = ItemStack.EMPTY;
            return;
        }

        if (ConfigHandler.areStacksEqual(droppedStack, previousMain)) {
            previousMain = ItemStack.EMPTY;
            droppedStack = ItemStack.EMPTY;
        }

        if (ConfigHandler.areStacksEqual(main, previousMain)) {
            previousMain = ItemStack.EMPTY;
        }

        if (!ConfigHandler.areStacksEqual(main, activeMain) && ConfigHandler.isCurrentItem(activeMain)) {
            previousMain = activeMain;
        }

        if (ConfigHandler.areStacksEqual(previousMain, offhand)) {
            previousMain = ItemStack.EMPTY;
        }

        activeMain = main;
    }

    public void forgetIfGone(Player player) {
        if (previousMain.isEmpty()) return;
        if (ConfigHandler.areStacksEqual(player.containerMenu.getCarried(), previousMain)) return;

        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (ConfigHandler.areStacksEqual(inventory.getItem(slot), previousMain)) return;
        }

        previousMain = ItemStack.EMPTY;
    }

    public void markItemDropped(ItemStack dropped) {
        this.droppedStack = dropped;
        this.dropCooldown = 2;
    }

}