package fr.biomegems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class BiomeGemsPlugin extends JavaPlugin implements Listener, TabExecutor {

    private GemItems items;
    private Abilities abilities;
    private GemExtras extras;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Long> lastUse = new HashMap<>();
    private final Map<UUID, Long> lastMessage = new HashMap<>();
    private final Set<UUID> animating = new HashSet<>();
    private final Map<UUID, Long> lastExtra = new HashMap<>();
    private final Map<UUID, ItemStack> pending = new HashMap<>();
    private final Random random = new Random();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        items = new GemItems(this);
        abilities = new Abilities(this);
        extras = new GemExtras(this);
        extras.registerRecipes();
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("gem") != null) {
            getCommand("gem").setExecutor(this);
            getCommand("gem").setTabCompleter(this);
        }
        // Passifs : toutes les 2 secondes
        getServer().getScheduler().runTaskTimer(this, this::passiveTick, 40L, 40L);
        // Affichage au-dessus de la barre de vie : toutes les 0,5 seconde
        getServer().getScheduler().runTaskTimer(this, this::hudTick, 10L, 10L);
        // Une seule gemme par joueur : verification chaque seconde
        getServer().getScheduler().runTaskTimer(this,
                () -> getServer().getOnlinePlayers().forEach(this::enforceSingleGem), 20L, 20L);
    }

    // ------------------------------------------------------------ passifs

    private void passiveTick() {
        for (Player p : getServer().getOnlinePlayers()) {
            ItemStack off = p.getInventory().getItemInOffHand();
            if (!items.isGem(off) || items.getEnergy(off) <= 0) continue;
            GemType t = items.getType(off);
            abilities.passive(p, t, inBiome(p, t));
        }
    }

    private boolean inBiome(Player p, GemType t) {
        String key = p.getLocation().getBlock().getBiome().getKey().getKey();
        return t.biomes.contains(key);
    }

    // ------------------------------------------------------------ pouvoirs

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        GemExtras.Kind kind = extras.getKind(item);
        if (kind != null) {
            if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable()
                    && !e.getPlayer().isSneaking()) return;
            e.setCancelled(true);
            if (e.getHand() != null) useExtra(e.getPlayer(), kind, e.getHand());
            return;
        }
        if (!items.isGem(item)) return;
        Player p = e.getPlayer();
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;
        e.setCancelled(true);
        use(p, item, p.isSneaking() ? 2 : 1);
    }

    private void use(Player p, ItemStack gem, int slot) {
        long now = System.currentTimeMillis();
        Long last = lastUse.get(p.getUniqueId());
        if (last != null && now - last < 250) return; // evite le double evenement main/main secondaire
        lastUse.put(p.getUniqueId(), now);

        int energy = items.getEnergy(gem);
        if (energy <= 0) {
            bar(p, "Ta gemme est brisée. Elle doit regagner de l'énergie.", NamedTextColor.RED);
            return;
        }
        GemType t = items.getType(gem);
        Map<String, Long> cd = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        String id = t.name() + slot;
        long ready = cd.getOrDefault(id, 0L);
        if (now < ready) {
            bar(p, "Recharge : " + ((ready - now + 999) / 1000) + " s", NamedTextColor.GRAY);
            return;
        }

        int tier = energy >= GemItems.MAX_ENERGY ? 2 : 1;
        boolean bonus = inBiome(p, t);
        if (!abilities.cast(p, t, slot, tier)) {
            bar(p, "Aucune cible.", NamedTextColor.GRAY);
            return;
        }
        double seconds = (slot == 1 ? 25 : 40) * (tier == 2 ? 0.8 : 1.0) * (bonus ? 0.7 : 1.0);
        cd.put(id, now + (long) (seconds * 1000));
        bar(p, (slot == 1 ? t.ability1 : t.ability2) + " !", t.color);
    }

    // ------------------------------------------------------------ energie, mort, respawn

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Iterator<ItemStack> it = e.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack s = it.next();
            if (items.isGem(s)) {
                ItemStack copy = s.clone();
                items.setEnergy(copy, items.getEnergy(copy) - 1);
                pending.put(victim.getUniqueId(), copy);
                it.remove();
                break;
            }
        }
        Player killer = victim.getKiller();
        if (killer != null && !killer.equals(victim)) changeEnergy(killer, +1);
    }

    private void changeEnergy(Player p, int delta) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!items.isGem(s)) continue;
            int old = items.getEnergy(s);
            int now = Math.max(0, Math.min(GemItems.MAX_ENERGY, old + delta));
            if (now != old) {
                items.setEnergy(s, now);
                inv.setItem(i, s);
                bar(p, "Énergie de ta gemme : " + now + "/" + GemItems.MAX_ENERGY, NamedTextColor.GREEN);
            }
            return;
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (!pending.containsKey(p.getUniqueId())) return;
        getServer().getScheduler().runTask(this, () -> giveBack(p));
    }

    private void giveBack(Player p) {
        ItemStack g = pending.remove(p.getUniqueId());
        if (g == null) return;
        PlayerInventory inv = p.getInventory();
        if (inv.getItemInOffHand().getType().isAir()) {
            inv.setItemInOffHand(g);
        } else {
            inv.addItem(g).values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        p.discoverRecipes(extras.recipeKeys());
        if (pending.containsKey(p.getUniqueId())) {
            giveBack(p);
        } else if (!p.hasPlayedBefore() && getConfig().getBoolean("give-on-first-join", false)) {
            GemType t = GemType.values()[random.nextInt(GemType.values().length)];
            giveGem(p, t, getConfig().getInt("start-energy", 3));
        }
    }

    /** Empeche d'utiliser une gemme (eclat d'amethyste) comme ingredient. */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack s : e.getInventory().getMatrix()) {
            if (items.isGem(s) || extras.getKind(s) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    // ------------------------------------------------------------ commandes

    // ------------------------------------------------------------ affichage (HUD) et coups

    private void hudTick() {
        long now = System.currentTimeMillis();
        for (Player p : getServer().getOnlinePlayers()) {
            ItemStack g = p.getInventory().getItemInOffHand();
            if (!items.isGem(g)) g = p.getInventory().getItemInMainHand();
            if (!items.isGem(g)) continue;
            Long msg = lastMessage.get(p.getUniqueId());
            if (msg != null && now - msg < 1500) continue; // laisse lire les messages
            GemType t = items.getType(g);
            int e = items.getEnergy(g);
            Map<String, Long> cd = cooldowns.getOrDefault(p.getUniqueId(), Map.of());
            Component hud = Component.text("◆ " + t.display + "  ", t.color)
                    .append(Component.text("■".repeat(e), NamedTextColor.YELLOW))
                    .append(Component.text("■".repeat(GemItems.MAX_ENERGY - e), NamedTextColor.DARK_GRAY))
                    .append(Component.text("   ① ", NamedTextColor.WHITE))
                    .append(status(cd, t, 1, now, e))
                    .append(Component.text("   ② ", NamedTextColor.WHITE))
                    .append(status(cd, t, 2, now, e));
            p.sendActionBar(hud);
        }
    }

    private Component status(Map<String, Long> cd, GemType t, int slot, long now, int energy) {
        if (energy <= 0) return Component.text("brisée", NamedTextColor.RED);
        String name = slot == 1 ? t.ability1 : t.ability2;
        long left = cd.getOrDefault(t.name() + slot, 0L) - now;
        if (left > 0) return Component.text(name + " " + ((left + 999) / 1000) + "s", NamedTextColor.RED);
        return Component.text(name + " ✔", NamedTextColor.GREEN);
    }

    /** Particules du biome a chaque coup porte (melee ou projectile). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Player attacker = null;
        if (e.getDamager() instanceof Player pl) {
            attacker = pl;
        } else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player sh) {
            attacker = sh;
        }
        if (attacker == null) return;
        ItemStack off = attacker.getInventory().getItemInOffHand();
        if (!items.isGem(off) || items.getEnergy(off) <= 0) return;
        Entity victim = e.getEntity();
        abilities.hit(victim.getLocation().add(0, victim.getHeight() / 2, 0), items.getType(off));
    }

    // ------------------------------------------------------------ une seule gemme, animation, energie

    private boolean hasGem(Player p) {
        for (ItemStack s : p.getInventory().getContents()) {
            if (items.isGem(s)) return true;
        }
        return false;
    }

    private void removeGems(Player p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (items.isGem(inv.getItem(i))) inv.setItem(i, null);
        }
    }

    /** Donne une gemme (et remplace celle que le joueur avait deja). */
    private void giveGem(Player p, GemType t, int energy) {
        removeGems(p);
        ItemStack g = items.create(t, energy);
        PlayerInventory inv = p.getInventory();
        if (inv.getItemInOffHand().getType().isAir()) {
            inv.setItemInOffHand(g);
        } else {
            inv.addItem(g).values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
        }
    }

    /** @return la nouvelle energie, ou -1 si le joueur n'a pas de gemme. */
    private int applyEnergy(Player p, int value, boolean relative) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!items.isGem(s)) continue;
            int now = Math.max(0, Math.min(GemItems.MAX_ENERGY, relative ? items.getEnergy(s) + value : value));
            items.setEnergy(s, now);
            inv.setItem(i, s);
            return now;
        }
        return -1;
    }

    private void startRoulette(Player target) {
        if (!animating.add(target.getUniqueId())) return;
        new GemRoulette(this, items).play(target, success -> {
            animating.remove(target.getUniqueId());
            if (!success || !target.isOnline()) return;
            GemType t = GemType.values()[random.nextInt(GemType.values().length)];
            giveGem(target, t, getConfig().getInt("start-energy", 3));
            target.showTitle(Title.title(Component.text(t.display, t.color),
                    Component.text("Voici ta gemme !", NamedTextColor.GRAY)));
        });
    }

    /** Garde une seule gemme par joueur : les autres tombent au sol. */
    private void enforceSingleGem(Player p) {
        PlayerInventory inv = p.getInventory();
        boolean kept = false;
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!items.isGem(s)) continue;
            if (!kept) {
                kept = true;
                if (s.getAmount() > 1) {
                    s.setAmount(1);
                    inv.setItem(i, s);
                }
                continue;
            }
            inv.setItem(i, null);
            Item drop = p.getWorld().dropItemNaturally(p.getLocation(), s);
            drop.setPickupDelay(100);
            bar(p, "Tu ne peux porter qu'une seule gemme.", NamedTextColor.RED);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && items.isGem(e.getItem().getItemStack()) && hasGem(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onInvClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p) {
            getServer().getScheduler().runTask(this, () -> enforceSingleGem(p));
        }
    }

    @EventHandler
    public void onInvDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p) {
            getServer().getScheduler().runTask(this, () -> enforceSingleGem(p));
        }
    }

    // ------------------------------------------------------------ objets Energie et Relance

    private ItemStack findGem(Player p) {
        for (ItemStack s : p.getInventory().getContents()) {
            if (items.isGem(s)) return s;
        }
        return null;
    }

    private void useExtra(Player p, GemExtras.Kind kind, EquipmentSlot hand) {
        long now = System.currentTimeMillis();
        Long last = lastExtra.get(p.getUniqueId());
        if (last != null && now - last < 250) return; // evite le double evenement des deux mains
        lastExtra.put(p.getUniqueId(), now);

        ItemStack gem = findGem(p);
        if (gem == null) {
            bar(p, "Tu n'as pas de gemme (utilise /biomegem start).", NamedTextColor.RED);
            return;
        }
        if (kind == GemExtras.Kind.ENERGY) {
            if (items.getEnergy(gem) >= GemItems.MAX_ENERGY) {
                bar(p, "Ta gemme est déjà à pleine énergie.", NamedTextColor.GRAY);
                return;
            }
            int energyNow = applyEnergy(p, 1, true);
            ItemStack it = p.getInventory().getItem(hand);
            if (it != null) {
                if (it.getAmount() <= 1) {
                    p.getInventory().setItem(hand, null);
                } else {
                    it.setAmount(it.getAmount() - 1);
                    p.getInventory().setItem(hand, it);
                }
            }
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
            bar(p, "Énergie de ta gemme : " + energyNow + "/" + GemItems.MAX_ENERGY, NamedTextColor.GREEN);
        } else {
            startReroll(p);
        }
    }

    private boolean removeOneExtra(Player p, GemExtras.Kind kind) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (extras.getKind(s) != kind) continue;
            if (s.getAmount() <= 1) {
                inv.setItem(i, null);
            } else {
                s.setAmount(s.getAmount() - 1);
                inv.setItem(i, s);
            }
            return true;
        }
        return false;
    }

    /** Animation puis nouvelle gemme au hasard (differente de l'actuelle, meme energie). */
    private void startReroll(Player p) {
        if (!animating.add(p.getUniqueId())) {
            bar(p, "Une animation est déjà en cours.", NamedTextColor.GRAY);
            return;
        }
        new GemRoulette(this, items).play(p, success -> {
            animating.remove(p.getUniqueId());
            if (!success || !p.isOnline()) return;
            ItemStack gem = findGem(p);
            if (gem == null || !removeOneExtra(p, GemExtras.Kind.REROLL)) {
                bar(p, "Relance annulée.", NamedTextColor.RED);
                return;
            }
            GemType old = items.getType(gem);
            int energy = items.getEnergy(gem);
            List<GemType> pool = new ArrayList<>(List.of(GemType.values()));
            pool.remove(old);
            GemType t = pool.get(random.nextInt(pool.size()));
            giveGem(p, t, energy);
            p.showTitle(Title.title(Component.text(t.display, t.color),
                    Component.text("Nouvelle gemme !", NamedTextColor.GRAY)));
        });
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 0) {
            s.sendMessage("/gem <1|2|list|give|energy|start|item>");
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "1", "2" -> {
                if (!(s instanceof Player p)) {
                    s.sendMessage("Commande réservée aux joueurs.");
                    return true;
                }
                ItemStack g = items.isGem(p.getInventory().getItemInOffHand())
                        ? p.getInventory().getItemInOffHand() : p.getInventory().getItemInMainHand();
                if (!items.isGem(g)) {
                    p.sendMessage("Tiens une gemme en main ou en main secondaire.");
                } else {
                    use(p, g, Integer.parseInt(a[0]));
                }
            }
            case "list" -> {
                for (GemType t : GemType.values()) {
                    s.sendMessage(t.name().toLowerCase(Locale.ROOT) + " - " + t.display + " | " + t.biomeLabel
                            + " | " + t.ability1 + " / " + t.ability2);
                }
            }
            case "give" -> {
                if (!s.hasPermission("biomegems.admin")) {
                    s.sendMessage("Permission manquante.");
                    return true;
                }
                if (a.length < 3) {
                    s.sendMessage("/gem give <joueur> <type> [énergie 0-5]");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(a[1]);
                GemType type = GemType.from(a[2]);
                if (target == null || type == null) {
                    s.sendMessage("Joueur ou type de gemme introuvable (/gem list).");
                    return true;
                }
                int energy = GemItems.MAX_ENERGY;
                if (a.length >= 4) {
                    try {
                        energy = Integer.parseInt(a[3]);
                    } catch (NumberFormatException ex) {
                        s.sendMessage("Énergie invalide.");
                        return true;
                    }
                }
                giveGem(target, type, energy);
                s.sendMessage(type.display + " donnée à " + target.getName() + ".");
            }
            case "energy" -> {
                if (!s.hasPermission("biomegems.admin")) {
                    s.sendMessage("Permission manquante.");
                    return true;
                }
                if (a.length < 3) {
                    s.sendMessage("/gem energy <joueur> <0-5 | +n | -n>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(a[1]);
                if (target == null) {
                    s.sendMessage("Joueur introuvable.");
                    return true;
                }
                boolean relative = a[2].startsWith("+") || a[2].startsWith("-");
                int value;
                try {
                    value = Integer.parseInt(a[2]);
                } catch (NumberFormatException ex) {
                    s.sendMessage("Valeur invalide.");
                    return true;
                }
                int now = applyEnergy(target, value, relative);
                if (now < 0) {
                    s.sendMessage(target.getName() + " n'a pas de gemme.");
                } else {
                    s.sendMessage("Énergie de la gemme de " + target.getName() + " : " + now + "/" + GemItems.MAX_ENERGY);
                    bar(target, "Énergie de ta gemme : " + now + "/" + GemItems.MAX_ENERGY, NamedTextColor.GREEN);
                }
            }
            case "start" -> {
                Player target;
                boolean other = a.length >= 2;
                if (other) {
                    if (!s.hasPermission("biomegems.admin")) {
                        s.sendMessage("Permission manquante.");
                        return true;
                    }
                    target = Bukkit.getPlayerExact(a[1]);
                    if (target == null) {
                        s.sendMessage("Joueur introuvable.");
                        return true;
                    }
                } else if (s instanceof Player self) {
                    if (!s.hasPermission("biomegems.start")) {
                        s.sendMessage("Permission manquante.");
                        return true;
                    }
                    target = self;
                } else {
                    s.sendMessage("/gem start <joueur>");
                    return true;
                }
                if (!other && hasGem(target)) {
                    s.sendMessage("Tu as déjà une gemme.");
                    return true;
                }
                startRoulette(target);
            }
            case "item" -> {
                if (!s.hasPermission("biomegems.admin")) {
                    s.sendMessage("Permission manquante.");
                    return true;
                }
                if (a.length < 3) {
                    s.sendMessage("/gem item <joueur> <energy|reroll> [quantité]");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(a[1]);
                if (target == null) {
                    s.sendMessage("Joueur introuvable.");
                    return true;
                }
                GemExtras.Kind kind = a[2].equalsIgnoreCase("energy") ? GemExtras.Kind.ENERGY
                        : a[2].equalsIgnoreCase("reroll") ? GemExtras.Kind.REROLL : null;
                if (kind == null) {
                    s.sendMessage("Type d'objet : energy ou reroll.");
                    return true;
                }
                int amount = 1;
                if (a.length >= 4) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(a[3])));
                    } catch (NumberFormatException ex) {
                        s.sendMessage("Quantité invalide.");
                        return true;
                    }
                }
                target.getInventory().addItem(extras.create(kind, amount))
                        .values().forEach(r -> target.getWorld().dropItemNaturally(target.getLocation(), r));
                s.sendMessage(amount + " objet(s) donné(s) à " + target.getName() + ".");
            }
            default -> s.sendMessage("/gem <1|2|list|give|energy|start|item>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String o : List.of("1", "2", "list", "give", "energy", "start", "item")) if (o.startsWith(a[0])) out.add(o);
        } else if (a.length == 2 && (a[0].equalsIgnoreCase("give") || a[0].equalsIgnoreCase("energy")
                || a[0].equalsIgnoreCase("start") || a[0].equalsIgnoreCase("item"))) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (a.length == 3 && a[0].equalsIgnoreCase("item")) {
            out.add("energy");
            out.add("reroll");
        } else if (a.length == 3 && a[0].equalsIgnoreCase("energy")) {
            for (int i = 0; i <= GemItems.MAX_ENERGY; i++) out.add(String.valueOf(i));
        } else if (a.length == 3 && a[0].equalsIgnoreCase("give")) {
            for (GemType t : GemType.values()) out.add(t.name().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    private void bar(Player p, String msg, TextColor color) {
        lastMessage.put(p.getUniqueId(), System.currentTimeMillis());
        p.sendActionBar(Component.text(msg, color));
    }
}
