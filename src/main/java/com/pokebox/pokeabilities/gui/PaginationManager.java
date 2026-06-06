package com.pokebox.pokeabilities.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class PaginationManager {

    private static PaginationManager instance;

    private int itemsPerPage;
    private int prevPageSlot;
    private int nextPageSlot;
    private int infoSlot;
    private Component prevPageName;
    private List<Component> prevPageLore;
    private Component nextPageName;
    private List<Component> nextPageLore;
    private Component pageInfoPrefix;

    public PaginationManager() {
        this.itemsPerPage = 45;
        this.prevPageSlot = 48;
        this.nextPageSlot = 50;
        this.infoSlot = 49;
        this.prevPageName = Component.text("Previous Page");
        this.nextPageName = Component.text("Next Page");
        this.prevPageLore = List.of(MiniMessage.miniMessage().deserialize("<gray>Click to go back"));
        this.nextPageLore = List.of(MiniMessage.miniMessage().deserialize("<gray>Click to go forward"));
        this.pageInfoPrefix = Component.text("Page ");
        instance = this;
    }

    public static PaginationManager getInstance() {
        if (instance == null) {
            instance = new PaginationManager();
        }
        return instance;
    }

    public Inventory createPage(Player player, String title, int size,
                                List<ItemStack> items, int page, int itemsPerPage) {
        int actualSize = Math.max(9, Math.min(size, 54));
        if (actualSize % 9 != 0) {
            actualSize = ((actualSize / 9) + 1) * 9;
        }
        if (actualSize > 54) actualSize = 54;

        Component titleComponent = MiniMessage.miniMessage().deserialize(title);
        Inventory inv = Bukkit.createInventory(null, actualSize, titleComponent);

        int effectiveItemsPerPage = Math.max(1, itemsPerPage > 0 ? itemsPerPage : this.itemsPerPage);
        int contentSlots = actualSize - 9;
        int maxPage = getMaxPage(items.size(), effectiveItemsPerPage);
        int currentPage = Math.max(0, Math.min(page, maxPage));

        List<Integer> pageSlots = getPageSlots(currentPage, effectiveItemsPerPage);
        int startIndex = currentPage * effectiveItemsPerPage;
        int endIndex = Math.min(startIndex + effectiveItemsPerPage, items.size());

        for (int i = 0; i < pageSlots.size() && (startIndex + i) < endIndex; i++) {
            int slot = pageSlots.get(i);
            if (slot < actualSize) {
                inv.setItem(slot, items.get(startIndex + i).clone());
            }
        }

        applyPaginationControls(inv, currentPage, maxPage, actualSize);

        return inv;
    }

    public int getMaxPage(int totalItems, int itemsPerPage) {
        if (totalItems <= 0 || itemsPerPage <= 0) return 0;
        return (int) Math.ceil((double) totalItems / itemsPerPage) - 1;
    }

    public void applyPaginationControls(Inventory inv, int currentPage, int maxPage) {
        applyPaginationControls(inv, currentPage, maxPage, inv.getSize());
    }

    public void applyPaginationControls(Inventory inv, int currentPage, int maxPage, int inventorySize) {
        if (inv == null) return;

        int bottomRowStart = inventorySize - 9;

        if (currentPage > 0 && (bottomRowStart + (prevPageSlot % 9)) < inventorySize) {
            int slot = bottomRowStart + (prevPageSlot % 9);
            if (slot < 0 || slot >= inventorySize) slot = prevPageSlot;
            inv.setItem(slot, createPageButton(Material.ARROW, prevPageName, prevPageLore));
        }

        if (currentPage < maxPage && (bottomRowStart + (nextPageSlot % 9)) < inventorySize) {
            int slot = bottomRowStart + (nextPageSlot % 9);
            if (slot < 0 || slot >= inventorySize) slot = nextPageSlot;
            inv.setItem(slot, createPageButton(Material.ARROW, nextPageName, nextPageLore));
        }

        if (maxPage > 0) {
            Component pageInfo = pageInfoPrefix
                    .append(Component.text(currentPage + 1))
                    .append(Component.text("/"))
                    .append(Component.text(maxPage + 1));
            int slot = bottomRowStart + (infoSlot % 9);
            if (slot < 0 || slot >= inventorySize) slot = infoSlot;
            inv.setItem(slot < inventorySize ? slot : infoSlot,
                    createPageButton(Material.PAPER, pageInfo, List.of()));
        }
    }

    public List<Integer> getPageSlots(int page, int itemsPerPage) {
        List<Integer> slots = new ArrayList<>();
        int startRow = 0;
        int endRow = 5;
        int cols = 9;
        int effectiveItemsPerPage = Math.max(1, itemsPerPage > 0 ? itemsPerPage : this.itemsPerPage);
        int count = 0;
        for (int row = startRow; row < endRow && count < effectiveItemsPerPage; row++) {
            for (int col = 0; col < cols && count < effectiveItemsPerPage; col++) {
                slots.add(row * 9 + col);
                count++;
            }
        }
        return slots;
    }

    private ItemStack createPageButton(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.lore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public void setItemsPerPage(int itemsPerPage) {
        this.itemsPerPage = Math.max(1, itemsPerPage);
    }

    public void setPrevPageSlot(int slot) {
        this.prevPageSlot = slot;
    }

    public void setNextPageSlot(int slot) {
        this.nextPageSlot = slot;
    }

    public void setInfoSlot(int slot) {
        this.infoSlot = slot;
    }

    public void setPrevPageName(Component name) {
        this.prevPageName = name;
    }

    public void setPrevPageLore(List<Component> lore) {
        this.prevPageLore = lore;
    }

    public void setNextPageName(Component name) {
        this.nextPageName = name;
    }

    public void setNextPageLore(List<Component> lore) {
        this.nextPageLore = lore;
    }

    public void setPageInfoPrefix(Component prefix) {
        this.pageInfoPrefix = prefix;
    }
}
