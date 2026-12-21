package fr.biomegems;

import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Set;

public enum GemType {
    DESERT("Gemme du Désert", NamedTextColor.GOLD, "Désert",
            Set.of("desert"),
            "Peau ignifuge (Résistance au feu)", "Tempête de sable", "Mirage"),
    JUNGLE("Gemme de la Jungle", NamedTextColor.GREEN, "Jungle, Jungle clairsemée, Bambouseraie",
            Set.of("jungle", "sparse_jungle", "bamboo_jungle"),
            "Agilité (Saut surélevé)", "Lianes", "Fléchettes empoisonnées"),
    OCEAN("Gemme de l'Océan", NamedTextColor.AQUA, "Tous les océans",
            Set.of("ocean", "deep_ocean", "cold_ocean", "deep_cold_ocean", "lukewarm_ocean",
                    "deep_lukewarm_ocean", "warm_ocean", "frozen_ocean", "deep_frozen_ocean"),
            "Marin (Respiration aquatique + Grâce du dauphin)", "Raz-de-marée", "Marée régénérante"),
    ICE("Gemme de la Glace", NamedTextColor.WHITE, "Pics de glace, plaines/taïga/pentes enneigées, pics gelés",
            Set.of("ice_spikes", "snowy_plains", "frozen_peaks", "jagged_peaks", "snowy_slopes",
                    "snowy_taiga", "frozen_river", "snowy_beach", "grove"),
            "Carapace de givre (Résistance)", "Gel", "Pont de glace"),
    BADLANDS("Gemme des Badlands", NamedTextColor.RED, "Badlands, Badlands érodées, Badlands boisées",
            Set.of("badlands", "eroded_badlands", "wooded_badlands"),
            "Fureur d'argile (Force)", "Rage rouge", "Éruption d'argile"),
    SWAMP("Gemme du Marais", NamedTextColor.DARK_GREEN, "Marais, Marais de mangrove",
            Set.of("swamp", "mangrove_swamp"),
            "Chance du marais (Chance II)", "Malédiction des marais", "Saut du crapaud"),
    DARK_FOREST("Gemme de la Forêt sombre", NamedTextColor.DARK_PURPLE, "Forêt sombre, Jardin pâle",
            Set.of("dark_forest", "pale_garden"),
            "Œil des ombres (Vision nocturne)", "Obscurité", "Ombre"),
    CHERRY("Gemme du Cerisier", NamedTextColor.LIGHT_PURPLE, "Bosquet de cerisiers",
            Set.of("cherry_grove"),
            "Cœur de pétale (Santé accrue)", "Pétales curatifs", "Vent de pétales"),
    SNOW("Gemme de la Neige", NamedTextColor.DARK_AQUA, "Plaines, taïga, pentes et plages enneigées, pics gelés",
            Set.of("snowy_plains", "snowy_taiga", "snowy_slopes", "snowy_beach", "frozen_peaks",
                    "jagged_peaks", "grove", "ice_spikes"),
            "Colosse des neiges (Résistance I + Force II)", "Tempête de neige", "Avalanche");

    public final String display;
    public final NamedTextColor color;
    public final String biomeLabel;
    public final Set<String> biomes;
    public final String passive;
    public final String ability1;
    public final String ability2;

    GemType(String display, NamedTextColor color, String biomeLabel, Set<String> biomes,
            String passive, String ability1, String ability2) {
        this.display = display;
        this.color = color;
        this.biomeLabel = biomeLabel;
        this.biomes = biomes;
        this.passive = passive;
        this.ability1 = ability1;
        this.ability2 = ability2;
    }

    public static GemType from(String name) {
        if (name == null) return null;
        for (GemType t : values()) {
            if (t.name().equalsIgnoreCase(name)) return t;
        }
        return null;
    }
}
