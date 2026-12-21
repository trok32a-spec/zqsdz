package fr.biomegems;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

import static org.bukkit.potion.PotionEffectType.*;

/** Passifs et pouvoirs actifs de chaque gemme. */
public final class Abilities {
    private final Plugin plugin;

    public Abilities(Plugin plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- passifs

    public void passive(Player p, GemType g, boolean bonus) {
        switch (g) {
            case DESERT -> {
                pas(p, FIRE_RESISTANCE, 0, 120);
                if (bonus) pas(p, SPEED, 0, 120);
            }
            case JUNGLE -> {
                pas(p, JUMP_BOOST, bonus ? 2 : 1, 120);
                if (bonus) pas(p, SPEED, 0, 120);
            }
            case OCEAN -> {
                pas(p, WATER_BREATHING, 0, 120);
                pas(p, DOLPHINS_GRACE, 0, 120);
                if (bonus) pas(p, CONDUIT_POWER, 0, 120);
            }
            case ICE -> pas(p, RESISTANCE, bonus ? 1 : 0, 120);
            case BADLANDS -> {
                pas(p, STRENGTH, 0, 120);
                if (bonus) pas(p, HASTE, 0, 120);
            }
            case SWAMP -> {
                pas(p, LUCK, 1, 120);
                if (bonus) pas(p, ABSORPTION, 0, 120);
            }
            case DARK_FOREST -> {
                pas(p, NIGHT_VISION, 0, 320);
                if (bonus) pas(p, SPEED, 0, 120);
            }
            case CHERRY -> {
                pas(p, HEALTH_BOOST, 0, 120);
                if (bonus) pas(p, REGENERATION, 0, 120);
            }
            case SNOW -> {
                pas(p, RESISTANCE, 0, 120);
                pas(p, STRENGTH, 1, 120);
                if (bonus) pas(p, SPEED, 0, 120);
            }
        }
    }

    // ---------------------------------------------------------------- actifs

    /** @return false si le pouvoir n'a pas pu etre lance (pas de cooldown consomme). */
    public boolean cast(Player p, GemType g, int slot, int tier) {
        double m = tier == 2 ? 1.5 : 1.0;
        boolean ok = switch (g) {
            case DESERT -> desert(p, slot, m);
            case JUNGLE -> jungle(p, slot, m);
            case OCEAN -> ocean(p, slot, m);
            case ICE -> ice(p, slot, m);
            case BADLANDS -> badlands(p, slot, m);
            case SWAMP -> swamp(p, slot, m);
            case DARK_FOREST -> darkForest(p, slot, m);
            case CHERRY -> cherry(p, slot, m, tier);
            case SNOW -> snow(p, slot, m);
        };
        if (ok) {
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1f, 1.2f);
        }
        return ok;
    }

    private boolean desert(Player p, int slot, double m) {
        if (slot == 1) { // Tempête de sable
            for (LivingEntity e : enemies(p, 6 * m)) {
                add(e, BLINDNESS, 4 * m, 0);
                add(e, SLOWNESS, 4 * m, 1);
            }
            fx(p.getLocation(), Particle.BLOCK, 150, Material.SAND.createBlockData());
        } else { // Mirage
            Vector v = p.getLocation().getDirection().multiply(1.8).setY(0.3);
            p.setVelocity(v);
            add(p, INVISIBILITY, 4 * m, 0);
            fx(p.getLocation(), Particle.CLOUD, 40, null);
        }
        return true;
    }

    private boolean jungle(Player p, int slot, double m) {
        if (slot == 1) { // Lianes : attire la cible la plus proche
            LivingEntity t = nearest(p, 14 * m);
            if (t == null) return false;
            Vector v = p.getLocation().toVector().subtract(t.getLocation().toVector());
            if (v.lengthSquared() > 0) v.normalize();
            t.setVelocity(v.multiply(1.5).setY(0.35));
            add(t, SLOWNESS, 3 * m, 1);
            fx(t.getLocation(), Particle.CLOUD, 20, null);
        } else { // Fléchettes empoisonnées
            for (LivingEntity e : enemies(p, 6 * m)) {
                add(e, POISON, 6 * m, 0);
                add(e, SLOWNESS, 3 * m, 0);
            }
            fx(p.getLocation(), Particle.SPORE_BLOSSOM_AIR, 80, null);
        }
        return true;
    }

    private boolean ocean(Player p, int slot, double m) {
        if (slot == 1) { // Raz-de-marée
            for (LivingEntity e : enemies(p, 6 * m)) {
                Vector v = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                if (v.lengthSquared() > 0) v.normalize();
                e.setVelocity(v.multiply(1.6).setY(0.5));
            }
            fx(p.getLocation(), Particle.SPLASH, 200, null);
        } else { // Marée régénérante
            add(p, REGENERATION, 6 * m, 1);
            add(p, DOLPHINS_GRACE, 10 * m, 1);
            add(p, CONDUIT_POWER, 15 * m, 0);
            fx(p.getLocation(), Particle.SPLASH, 100, null);
        }
        return true;
    }

    private boolean ice(Player p, int slot, double m) {
        if (slot == 1) { // Gel
            for (LivingEntity e : enemies(p, 6 * m)) {
                add(e, SLOWNESS, 3 * m, 3);
                add(e, MINING_FATIGUE, 3 * m, 1);
                e.setFreezeTicks(140);
            }
            fx(p.getLocation(), Particle.SNOWFLAKE, 200, null);
            return true;
        }
        // Pont de glace (disparait apres 5 secondes)
        Vector d = p.getLocation().getDirection().setY(0);
        if (d.lengthSquared() < 1e-4) return false;
        d.normalize();
        int len = (int) (8 * m);
        List<Block> placed = new ArrayList<>();
        for (int i = 0; i <= len; i++) {
            Block b = p.getLocation().add(d.clone().multiply(i)).subtract(0, 1, 0).getBlock();
            if (b.getType().isAir()) {
                b.setType(Material.PACKED_ICE);
                placed.add(b);
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Block b : placed) {
                if (b.getType() == Material.PACKED_ICE) b.setType(Material.AIR);
            }
        }, 100L);
        return true;
    }

    private boolean badlands(Player p, int slot, double m) {
        if (slot == 1) { // Rage rouge
            add(p, STRENGTH, 8 * m, 1);
            add(p, SPEED, 8 * m, 0);
            fx(p.getLocation(), Particle.FLAME, 60, null);
        } else { // Éruption d'argile
            for (LivingEntity e : enemies(p, 5 * m)) {
                e.damage(6 * m, p);
                e.setVelocity(new Vector(0, 0.9, 0));
            }
            fx(p.getLocation(), Particle.BLOCK, 150, Material.RED_TERRACOTTA.createBlockData());
        }
        return true;
    }

    private boolean swamp(Player p, int slot, double m) {
        if (slot == 1) { // Malédiction des marais
            for (LivingEntity e : enemies(p, 7 * m)) {
                add(e, WITHER, 4 * m, 0);
                add(e, WEAKNESS, 8 * m, 0);
            }
            fx(p.getLocation(), Particle.SPORE_BLOSSOM_AIR, 120, null);
        } else { // Saut du crapaud
            Vector v = p.getLocation().getDirection().setY(0).multiply(1.3).setY(0.9);
            p.setVelocity(v);
            add(p, SLOW_FALLING, 5, 0);
            fx(p.getLocation(), Particle.SPLASH, 40, null);
        }
        return true;
    }

    private boolean darkForest(Player p, int slot, double m) {
        if (slot == 1) { // Obscurité
            for (LivingEntity e : enemies(p, 8 * m)) {
                add(e, DARKNESS, 8 * m, 0);
                add(e, BLINDNESS, 3, 0);
            }
            fx(p.getLocation(), Particle.SQUID_INK, 100, null);
        } else { // Ombre
            add(p, INVISIBILITY, 8 * m, 0);
            add(p, SPEED, 4 * m, 1);
            fx(p.getLocation(), Particle.SMOKE, 60, null);
        }
        return true;
    }

    private boolean snow(Player p, int slot, double m) {
        if (slot == 1) { // Tempête de neige
            for (LivingEntity e : enemies(p, 7 * m)) {
                add(e, BLINDNESS, 3 * m, 0);
                add(e, SLOWNESS, 4 * m, 1);
                e.setFreezeTicks(140);
            }
            fx(p.getLocation(), Particle.SNOWFLAKE, 250, null);
        } else { // Avalanche
            for (LivingEntity e : enemies(p, 5 * m)) {
                Vector v = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                if (v.lengthSquared() > 0) v.normalize();
                e.damage(4 * m, p);
                e.setVelocity(v.multiply(1.4).setY(0.4));
                add(e, SLOWNESS, 2 * m, 1);
            }
            fx(p.getLocation(), Particle.CLOUD, 150, null);
        }
        return true;
    }

    private boolean cherry(Player p, int slot, double m, int tier) {
        if (slot == 1) { // Pétales curatifs
            p.addPotionEffect(new PotionEffect(INSTANT_HEALTH, 1, tier == 2 ? 1 : 0));
            add(p, REGENERATION, 5 * m, 1);
            fx(p.getLocation(), Particle.CHERRY_LEAVES, 80, null);
        } else { // Vent de pétales
            for (LivingEntity e : enemies(p, 6 * m)) {
                add(e, LEVITATION, 2 * m, 0);
            }
            fx(p.getLocation(), Particle.CHERRY_LEAVES, 200, null);
        }
        return true;
    }

    // ---------------------------------------------------------------- outils

    /** Particules a chaque coup porte avec une gemme (selon son biome). */
    public void hit(Location l, GemType g) {
        switch (g) {
            case DESERT -> hitFx(l, Particle.BLOCK, 14, Material.SAND.createBlockData());
            case JUNGLE -> hitFx(l, Particle.BLOCK, 14, Material.JUNGLE_LEAVES.createBlockData());
            case OCEAN -> hitFx(l, Particle.SPLASH, 20, null);
            case ICE -> hitFx(l, Particle.SNOWFLAKE, 16, null);
            case BADLANDS -> hitFx(l, Particle.BLOCK, 14, Material.RED_TERRACOTTA.createBlockData());
            case SWAMP -> hitFx(l, Particle.BLOCK, 14, Material.MUD.createBlockData());
            case DARK_FOREST -> hitFx(l, Particle.SMOKE, 14, null);
            case CHERRY -> hitFx(l, Particle.CHERRY_LEAVES, 14, null);
            case SNOW -> {
                hitFx(l, Particle.SNOWFLAKE, 14, null);
                hitFx(l, Particle.BLOCK, 8, Material.SNOW_BLOCK.createBlockData());
            }
        }
    }

    private static <T> void hitFx(Location l, Particle particle, int count, T data) {
        l.getWorld().spawnParticle(particle, l, count, 0.3, 0.4, 0.3, 0.05, data);
    }

    private List<LivingEntity> enemies(Player p, double r) {
        List<LivingEntity> list = new ArrayList<>();
        for (Entity en : p.getNearbyEntities(r, r, r)) {
            if (!(en instanceof LivingEntity le) || en instanceof ArmorStand) continue;
            if (le instanceof Player o
                    && (o.getGameMode() == GameMode.CREATIVE || o.getGameMode() == GameMode.SPECTATOR)) continue;
            if (le.getLocation().distanceSquared(p.getLocation()) > r * r) continue;
            list.add(le);
        }
        return list;
    }

    private LivingEntity nearest(Player p, double r) {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : enemies(p, r)) {
            double d = e.getLocation().distanceSquared(p.getLocation());
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    private static void add(LivingEntity e, PotionEffectType type, double seconds, int amp) {
        e.addPotionEffect(new PotionEffect(type, (int) (seconds * 20), amp));
    }

    private static void pas(Player p, PotionEffectType type, int amp, int ticks) {
        p.addPotionEffect(new PotionEffect(type, ticks, amp, true, false, true));
    }

    private static <T> void fx(Location l, Particle particle, int count, T data) {
        l.getWorld().spawnParticle(particle, l.clone().add(0, 1, 0), count, 1.5, 1, 1.5, 0.05, data);
    }
}
