package com.pokebox.pokeabilities.menu;

import com.pokebox.pokeabilities.gui.GuiManager;
import com.pokebox.pokeabilities.gui.GuiManager.GuiAction;
import com.pokebox.pokeabilities.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class MenuBuilder {

    private final Inventory inventory;
    private final Map<Integer, GuiAction> actions;
    private final int rows;

    private MenuBuilder(String title, int rows) {
        Component titleComponent;
        try {
            titleComponent = MiniMessage.miniMessage().deserialize(title);
        } catch (Exception e) {
            titleComponent = Component.text(title);
        }
        this.inventory = Bukkit.createInventory(null, rows * 9, titleComponent);
        this.actions = new HashMap<>();
        this.rows = rows;
    }

    private MenuBuilder(Component title, int rows) {
        this.inventory = Bukkit.createInventory(null, rows * 9, title);
        this.actions = new HashMap<>();
        this.rows = rows;
    }

    public static MenuBuilder create(String title, int rows) {
        int r = Math.max(1, Math.min(6, rows));
        return new MenuBuilder(title, r);
    }

    public static MenuBuilder create(Component title, int rows) {
        int r = Math.max(1, Math.min(6, rows));
        return new MenuBuilder(title, r);
    }

    public MenuBuilder setItem(int slot, ItemStack item, GuiAction action) {
        if (slot < 0 || slot >= inventory.getSize()) return this;
        if (item != null) {
            inventory.setItem(slot, item.clone());
        }
        if (action != null) {
            actions.put(slot, action);
        }
        return this;
    }

    public MenuBuilder setItem(int slot, Material material, String name, List<String> lore, GuiAction action) {
        return setItem(slot, material, name, lore, 0, false, action);
    }

    public MenuBuilder setItem(int slot, Material material, Component name, List<Component> lore,
                                GuiAction action) {
        return setItem(slot, material, name, lore, 0, false, action);
    }

    public MenuBuilder setItem(int slot, Material material, String name, List<String> lore,
                                int customModelData, boolean glow, GuiAction action) {
        ItemStack item = createItemStack(material, name, lore, 1, customModelData, glow);
        return setItem(slot, item, action);
    }

    public MenuBuilder setItem(int slot, Material material, Component name, List<Component> lore,
                                int customModelData, boolean glow, GuiAction action) {
        ItemStack item = createItemStack(material, name, lore, 1, customModelData, glow);
        return setItem(slot, item, action);
    }

    public MenuBuilder setItem(int slot, Material material, String name, List<String> lore,
                                int amount, int customModelData, boolean glow, GuiAction action) {
        ItemStack item = createItemStack(material, name, lore, amount, customModelData, glow);
        return setItem(slot, item, action);
    }

    public MenuBuilder fill(Material material) {
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null || inventory.getItem(i).getType() == Material.AIR) {
                setItem(i, material, " ", List.of(), 0, false, null);
            }
        }
        return this;
    }

    public MenuBuilder fillRow(int row, Material material) {
        int start = row * 9;
        int end = start + 9;
        for (int i = start; i < end && i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null || inventory.getItem(i).getType() == Material.AIR) {
                setItem(i, material, " ", List.of(), 0, false, null);
            }
        }
        return this;
    }

    public MenuBuilder border(Material material) {
        int size = inventory.getSize();
        int rowCount = size / 9;

        for (int i = 0; i < 9; i++) {
            if (inventory.getItem(i) == null || inventory.getItem(i).getType() == Material.AIR) {
                setItem(i, material, " ", List.of(), 0, false, null);
            }
        }

        for (int i = size - 9; i < size; i++) {
            if (inventory.getItem(i) == null || inventory.getItem(i).getType() == Material.AIR) {
                setItem(i, material, " ", List.of(), 0, false, null);
            }
        }

        for (int r = 1; r < rowCount - 1; r++) {
            int left = r * 9;
            int right = left + 8;
            if (inventory.getItem(left) == null || inventory.getItem(left).getType() == Material.AIR) {
                setItem(left, material, " ", List.of(), 0, false, null);
            }
            if (inventory.getItem(right) == null || inventory.getItem(right).getType() == Material.AIR) {
                setItem(right, material, " ", List.of(), 0, false, null);
            }
        }

        return this;
    }

    public MenuBuilder pagination(int currentPage, int maxPage, Consumer<Integer> pageConsumer) {
        if (currentPage > 0) {
            int prevSlot = inventory.getSize() - 9;
            ItemStack prevItem = createItemStack(Material.ARROW,
                    "<yellow>Previous Page",
                    List.of("<gray>Page " + currentPage + " of " + (maxPage + 1)),
                    1, 0, false);
            setItem(prevSlot, prevItem, new GuiAction(GuiAction.Type.PREV_PAGE, null));
        }

        if (currentPage < maxPage) {
            int nextSlot = inventory.getSize() - 1;
            ItemStack nextItem = createItemStack(Material.ARROW,
                    "<yellow>Next Page",
                    List.of("<gray>Page " + (currentPage + 2) + " of " + (maxPage + 1)),
                    1, 0, false);
            setItem(nextSlot, nextItem, new GuiAction(GuiAction.Type.NEXT_PAGE, null));
        }

        int infoSlot = inventory.getSize() - 5;
        ItemStack infoItem = createItemStack(Material.PAPER,
                "<yellow>Page " + (currentPage + 1) + "/" + (maxPage + 1),
                List.of("<gray>Viewing page " + (currentPage + 1) + " of " + (maxPage + 1)),
                1, 0, false);
        setItem(infoSlot, infoItem, null);

        return this;
    }

    public Inventory build() {
        return inventory;
    }

    public Map<Integer, GuiAction> getActions() {
        return Map.copyOf(actions);
    }

    public static ItemStack createItemStack(Material material, String name, List<String> lore,
                                             int amount, int customModelData, boolean glow) {
        if (material == null || !material.isItem()) material = Material.BARRIER;
        int a = Math.max(1, Math.min(amount, material.getMaxStackSize()));

        ItemStack item = new ItemStack(material, a);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        if (name != null && !name.isEmpty()) {
            try {
                meta.displayName(MiniMessage.miniMessage().deserialize(name));
            } catch (Exception e) {
                meta.displayName(Component.text(name));
            }
        }

        if (lore != null && !lore.isEmpty()) {
            List<Component> loreComponents = new ArrayList<>();
            for (String line : lore) {
                if (line != null) {
                    try {
                        loreComponents.add(MiniMessage.miniMessage().deserialize(line));
                    } catch (Exception e) {
                        loreComponents.add(Component.text(line));
                    }
                }
            }
            meta.lore(loreComponents);
        }

        if (customModelData > 0) {
            meta.setCustomModelData(customModelData);
        }

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                ItemFlag.HIDE_ENCHANTS);
        if (ItemBuilder.getHideSpecificsFlag() != null) {
            meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
        }

        if (glow) {
            try {
                meta.setEnchantmentGlintOverride(true);
            } catch (NoSuchMethodError e) {
                try {
                    meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                    meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                } catch (Exception ignored) {
                }
            }
        }

        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack createItemStack(Material material, Component name, List<Component> lore,
                                             int amount, int customModelData, boolean glow) {
        if (material == null || !material.isItem()) material = Material.BARRIER;
        int a = Math.max(1, Math.min(amount, material.getMaxStackSize()));

        ItemStack item = new ItemStack(material, a);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        if (name != null) {
            meta.displayName(name);
        }

        if (lore != null && !lore.isEmpty()) {
            meta.lore(lore);
        }

        if (customModelData > 0) {
            meta.setCustomModelData(customModelData);
        }

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE,
                ItemFlag.HIDE_ENCHANTS);
        if (ItemBuilder.getHideSpecificsFlag() != null) {
            meta.addItemFlags(ItemBuilder.getHideSpecificsFlag());
        }

        if (glow) {
            try {
                meta.setEnchantmentGlintOverride(true);
            } catch (NoSuchMethodError e) {
                try {
                    meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                    meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                } catch (Exception ignored) {
                }
            }
        }

        item.setItemMeta(meta);
        return item;
    }
}
