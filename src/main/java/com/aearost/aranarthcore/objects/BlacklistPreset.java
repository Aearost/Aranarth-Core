package com.aearost.aranarthcore.objects;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class BlacklistPreset {

    private String name;
    private List<ItemStack> items;

    public BlacklistPreset(String name, List<ItemStack> items) {
        this.name = Objects.nonNull(name) ? name : "";
        this.items = Objects.nonNull(items) ? items : new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<ItemStack> getItems() {
        return items;
    }

    public void setItems(List<ItemStack> items) {
        this.items = Objects.nonNull(items) ? items : new ArrayList<>();
    }
}
