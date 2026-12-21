package fr.biomegems;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Animation : toutes les gemmes tournent autour du joueur puis convergent vers lui. */
public final class GemRoulette {
    private static final int DURATION = 110; // ticks (5,5 secondes)

    private final Plugin plugin;
    private final GemItems items;

    public GemRoulette(Plugin plugin, GemItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    /** @param done appele a la fin : true si l'animation est allee au bout, false si elle a ete interrompue. */
    public void play(Player p, Consumer<Boolean> done) {
        GemType[] types = GemType.values();
        List<ItemDisplay> displays = new ArrayList<>();
        for (GemType t : types) {
            ItemDisplay d = p.getWorld().spawn(p.getLocation(), ItemDisplay.class, disp -> {
                disp.setItemStack(items.create(t, GemItems.MAX_ENERGY));
                disp.setBillboard(Display.Billboard.CENTER);
                disp.setPersistent(false);
                disp.setTeleportDuration(2);
                disp.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                        new Vector3f(0.6f, 0.6f, 0.6f), new AxisAngle4f()));
            });
            displays.add(d);
        }

        new BukkitRunnable() {
            int tick = 0;
            double angle = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    clear(displays);
                    cancel();
                    done.accept(false);
                    return;
                }
                Location c = p.getLocation();
                double progress = tick / (double) DURATION;
                angle += 0.08 + 0.35 * progress * progress; // tourne de plus en plus vite
                double radius = tick < 70 ? 1.7 : 1.7 * (1 - (tick - 70) / 40.0) + 0.1;

                int n = displays.size();
                for (int i = 0; i < n; i++) {
                    double a = angle + i * (2 * Math.PI / n);
                    Location l = c.clone().add(Math.cos(a) * radius, 1.0 + 0.35 * Math.sin(a * 2 + i),
                            Math.sin(a) * radius);
                    displays.get(i).teleport(l);
                }
                p.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(0, 1, 0), 2,
                        radius * 0.5, 0.5, radius * 0.5, 0.01);
                if (tick % 6 == 0) {
                    p.getWorld().playSound(c, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, (float) (0.7 + progress));
                }

                if (tick >= DURATION) {
                    clear(displays);
                    p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, c.clone().add(0, 1, 0), 60,
                            0.4, 0.6, 0.4, 0.3);
                    p.getWorld().playSound(c, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                    cancel();
                    done.accept(true);
                    return;
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static void clear(List<ItemDisplay> displays) {
        for (ItemDisplay d : displays) d.remove();
        displays.clear();
    }
}
