package fr.biomegems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Creation et lecture des objets "gemme" (donnees stockees dans le PersistentDataContainer). */
public final class GemItems {
    public static final int MAX_ENERGY = 5;

    private final NamespacedKey typeKey;
    private final NamespacedKey energyKey;

    public GemItems(Plugin plugin) {
        this.typeKey = new NamespacedKey(plugin, "gem_type");
        this.energyKey = new NamespacedKey(plugin, "gem_energy");
    }

    public ItemStack create(GemType type, int energy) {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        write(item, type, energy);
        return item;
    }

    public boolean isGem(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(typeKey, PersistentDataType.STRING);
    }

    public GemType getType(ItemStack item) {
        String s = item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        return GemType.from(s);
    }

    public int getEnergy(ItemStack item) {
        Integer v = item.getItemMeta().getPersistentDataContainer().get(energyKey, PersistentDataType.INTEGER);
        return v == null ? 0 : v;
    }

    public void setEnergy(ItemStack item, int energy) {
        write(item, getType(item), energy);
    }

    private void write(ItemStack item, GemType type, int energy) {
        int e = Math.max(0, Math.min(MAX_ENERGY, energy));
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.name());
        meta.getPersistentDataContainer().set(energyKey, PersistentDataType.INTEGER, e);
        meta.setMaxStackSize(1);
        // Modele du resource pack BiomeGems (assets/biomegems/items/<nom>.json)
        meta.setItemModel(NamespacedKey.fromString("biomegems:"
                + (e <= 0 ? "broken" : type.name().toLowerCase(java.util.Locale.ROOT))));

        String state = e <= 0 ? "Brisée" : (e >= MAX_ENERGY ? "Pristine" : "Énergie " + e);
        meta.displayName(line(type.display + " (" + state + ")", type.color));

        List<Component> lore = new ArrayList<>();
        lore.add(line("Énergie : " + "■".repeat(e) + "□".repeat(MAX_ENERGY - e), NamedTextColor.GRAY));
        lore.add(line("Biomes : " + type.biomeLabel, NamedTextColor.DARK_GRAY));
        lore.add(Component.empty());
        lore.add(line("Passif (main secondaire) : " + type.passive, NamedTextColor.YELLOW));
        lore.add(line("Clic droit : " + type.ability1, NamedTextColor.WHITE));
        lore.add(line("Sneak + clic droit : " + type.ability2, NamedTextColor.WHITE));
        lore.add(Component.empty());
        lore.add(line("Dans son biome : bonus passif + recharge -30 %", NamedTextColor.GREEN));
        lore.add(line("Énergie max : pouvoirs renforcés", NamedTextColor.GREEN));
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(e >= MAX_ENERGY);
        item.setItemMeta(meta);
    }

    private static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
