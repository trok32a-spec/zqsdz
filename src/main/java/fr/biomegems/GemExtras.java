package fr.biomegems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Objets craftables : Energie (+1 energie) et Relance (change la gemme au hasard). */
public final class GemExtras {
    public enum Kind { ENERGY, REROLL }

    private final Plugin plugin;
    private final NamespacedKey kindKey;
    private final NamespacedKey energyRecipe;
    private final NamespacedKey rerollRecipe;

    public GemExtras(Plugin plugin) {
        this.plugin = plugin;
        this.kindKey = new NamespacedKey(plugin, "extra_kind");
        this.energyRecipe = new NamespacedKey(plugin, "energy_item");
        this.rerollRecipe = new NamespacedKey(plugin, "reroll_item");
    }

    public ItemStack create(Kind kind, int amount) {
        boolean energy = kind == Kind.ENERGY;
        ItemStack item = new ItemStack(energy ? Material.PRISMARINE_CRYSTALS : Material.ECHO_SHARD, amount);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(kindKey, PersistentDataType.STRING, kind.name());
        meta.displayName(line(energy ? "Énergie" : "Relance de gemme",
                energy ? NamedTextColor.YELLOW : NamedTextColor.LIGHT_PURPLE));
        meta.lore(List.of(
                line(energy ? "Clic droit : +1 énergie à ta gemme" : "Clic droit : change ta gemme au hasard",
                        NamedTextColor.GRAY),
                line(energy ? "Énergie max : 5" : "Ton énergie est conservée", NamedTextColor.DARK_GRAY)));
        meta.setEnchantmentGlintOverride(true);
        meta.setItemModel(NamespacedKey.fromString("biomegems:" + (energy ? "energy" : "reroll")));
        item.setItemMeta(meta);
        return item;
    }

    public Kind getKind(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String s = item.getItemMeta().getPersistentDataContainer().get(kindKey, PersistentDataType.STRING);
        if (s == null) return null;
        try {
            return Kind.valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public List<NamespacedKey> recipeKeys() {
        return List.of(energyRecipe, rerollRecipe);
    }

    public void registerRecipes() {
        Bukkit.removeRecipe(energyRecipe);
        Bukkit.removeRecipe(rerollRecipe);

        // Energie : diamants + lingots d'or + bloc d'amethyste
        ShapedRecipe e = new ShapedRecipe(energyRecipe, create(Kind.ENERGY, 1));
        e.shape("DGD", "GAG", "DGD");
        e.setIngredient('D', Material.DIAMOND);
        e.setIngredient('G', Material.GOLD_INGOT);
        e.setIngredient('A', Material.AMETHYST_BLOCK);
        Bukkit.addRecipe(e);

        // Relance : perles d'Ender + diamants + etoile du Nether
        ShapedRecipe r = new ShapedRecipe(rerollRecipe, create(Kind.REROLL, 1));
        r.shape("EDE", "DND", "EDE");
        r.setIngredient('E', Material.ENDER_PEARL);
        r.setIngredient('D', Material.DIAMOND);
        r.setIngredient('N', Material.NETHER_STAR);
        Bukkit.addRecipe(r);
    }

    private static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
