package com.weapontraits;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.NamespacedKey;

import java.util.*;

public final class WeaponTraitsPlugin extends JavaPlugin implements Listener {
    private final Random random = new Random();
    private NamespacedKey weaponKey, levelKey, damageKey;
    private enum Weapon {
        SWORD("Sword", Material.IRON_SWORD),
        AXE("Axe", Material.IRON_AXE),
        SPEAR("Spear", Material.IRON_SPEAR),
        MACE("Mace", Material.MACE),
        TRIDENT("Trident", Material.TRIDENT);
        final String display; final Material material;
        Weapon(String display, Material material) { this.display = display; this.material = material; }
    }

    @Override public void onEnable() {
        saveDefaultConfig();
        weaponKey = new NamespacedKey(this, "weapon");
        levelKey = new NamespacedKey(this, "weapon_level");
        damageKey = new NamespacedKey(this, "trait_damage");
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("about")).setExecutor((sender, command, label, args) -> {
            sender.sendMessage("§8§m--------------------------------");
            sender.sendMessage("§6§lWeaponTraitsSMP");
            sender.sendMessage("§7This mod was made by §e§lJestire§7.");
            sender.sendMessage("§8§m--------------------------------");
            return true;
        });
        Objects.requireNonNull(getCommand("weapontraits")).setExecutor((sender, command, label, args) -> {
            if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
                if (!sender.hasPermission("weapontraits.admin")) { sender.sendMessage("§cNo permission."); return true; }
                reloadConfig(); sender.sendMessage("§aWeaponTraits config reloaded."); return true;
            }
            if (sender instanceof Player p) {
                String w = getConfig().getString("players." + p.getUniqueId() + ".weapon");
                int level = getConfig().getInt("players." + p.getUniqueId() + ".level", 0);
                p.sendMessage("§6Your weapon: §e" + (w == null ? "Not assigned" : w) + " §7| §6Level: §e" + level);
            } else sender.sendMessage("Use /weapontraits reload as an admin.");
            return true;
        });
        for (Player p : Bukkit.getOnlinePlayers()) ensureAssigned(p);
        getLogger().info("WeaponTraitsSMP enabled.");
    }

    @Override public void onDisable() { saveConfig(); }

    @EventHandler public void onJoin(PlayerJoinEvent event) { ensureAssigned(event.getPlayer()); }

    @EventHandler public void onRespawn(PlayerRespawnEvent event) {
        if (!getConfig().getBoolean("restore-on-respawn", true)) return;
        Bukkit.getScheduler().runTask(this, () -> {
            Player p = event.getPlayer();
            if (getWeapon(p) != null && !hasTraitWeapon(p)) giveWeapon(p, getWeapon(p), getLevel(p));
        });
    }

    @EventHandler public void onKill(PlayerDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || killer.equals(event.getEntity())) return;
        Weapon weapon = getWeapon(killer);
        if (weapon == null) return;
        int old = getLevel(killer);
        int max = Math.max(1, getConfig().getInt("max-level", 30));
        int next = Math.min(max, old + 1);
        if (next == old) {
            killer.sendMessage("§cYour " + weapon.display + " is already at max level " + max + "!");
            return;
        }
        setLevel(killer, next);
        updateWeapon(killer, weapon, next);
        killer.sendTitle("§6WEAPON LEVEL UP!", "§e" + weapon.display + " §7Level §a" + next, 5, 35, 10);
        killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.3f);
        killer.sendMessage("§aKill confirmed! Your " + weapon.display + " is now level §e" + next + "§a.");
    }

    private void ensureAssigned(Player p) {
        Weapon existing = getWeapon(p);
        if (existing != null) {
            if (!hasTraitWeapon(p)) giveWeapon(p, existing, getLevel(p));
            return;
        }
        Weapon chosen = Weapon.values()[random.nextInt(Weapon.values().length)];
        setWeapon(p, chosen);
        setLevel(p, 0);
        rollAnimation(p, chosen);
    }

    private void rollAnimation(Player p, Weapon chosen) {
        Weapon[] options = Weapon.values();
        org.bukkit.entity.ItemDisplay[] displays = new org.bukkit.entity.ItemDisplay[options.length];

        // Spawn all five weapon models in a ring around the player.
        for (int i = 0; i < options.length; i++) {
            final int slot = i;
            Location spot = ringLocation(p, i, options.length);
            displays[i] = p.getWorld().spawn(spot, org.bukkit.entity.ItemDisplay.class, display -> {
                display.setItemStack(new ItemStack(options[slot].material));
                display.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
                display.setGlowing(false);
                display.setCustomName("§f" + options[slot].display);
                display.setCustomNameVisible(true);
                display.setPersistent(false);
            });
        }

        int duration = Math.max(20, getConfig().getInt("roll-duration-ticks", 60));
        new BukkitRunnable() {
            int elapsed = 0;
            int selected = 0;
            int wait = 0;
            int interval = 2;

            @Override public void run() {
                if (!p.isOnline() || elapsed >= duration) {
                    for (org.bukkit.entity.ItemDisplay display : displays) {
                        if (display != null && display.isValid()) display.remove();
                    }
                    if (p.isOnline()) {
                        p.sendTitle("§6§l" + chosen.display.toUpperCase(),
                            "§aTHIS IS YOUR WEAPON!", 10, 60, 20);
                        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                        p.spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0),
                            35, 0.6, 0.8, 0.6, 0.15);
                        giveWeapon(p, chosen, 0);
                    }
                    cancel();
                    return;
                }

                // Keep the ring centered on the player, even if they move.
                for (int i = 0; i < displays.length; i++) {
                    org.bukkit.entity.ItemDisplay display = displays[i];
                    if (display == null || !display.isValid()) continue;
                    display.teleport(ringLocation(p, i, options.length));
                    display.setGlowing(i == selected);
                    display.setCustomName((i == selected ? "§e§l▶ " : "§7") + options[i].display);
                }

                wait += 2;
                if (wait >= interval) {
                    wait = 0;
                    selected = (selected + 1) % options.length;
                    float pitch = 0.8f + (float) elapsed / duration;
                    p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, pitch);
                    // The highlight starts fast and gradually slows down.
                    double progress = (double) elapsed / duration;
                    interval = progress < 0.55 ? 2 : progress < 0.78 ? 4 : progress < 0.92 ? 6 : 10;
                }
                elapsed += 2;
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    private Location ringLocation(Player p, int index, int count) {
        double angle = (Math.PI * 2.0 * index / count) - Math.PI / 2.0;
        double radius = 2.0;
        return p.getLocation().clone().add(Math.cos(angle) * radius, 1.25,
            Math.sin(angle) * radius);
    }

    private void giveWeapon(Player p, Weapon w, int level) {
        ItemStack item = createWeapon(w, level);
        HashMap<Integer, ItemStack> leftovers = p.getInventory().addItem(item);
        leftovers.values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
    }

    private void updateWeapon(Player p, Weapon w, int level) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (isTraitWeapon(item)) { inv.setItem(i, createWeapon(w, level)); return; }
        }
        giveWeapon(p, w, level);
    }

    private ItemStack createWeapon(Weapon w, int level) {
        ItemStack item = new ItemStack(w.material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§6§l" + w.display + " §8[§eLevel " + level + "§8]");
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.STRING, w.name());
        meta.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, level);
        double damage = level * getConfig().getDouble("damage-per-level", 0.5);
        meta.getPersistentDataContainer().set(damageKey, PersistentDataType.DOUBLE, damage);
        if (damage > 0) {
            AttributeModifier modifier = new AttributeModifier(
                new NamespacedKey(this, "level_damage"), damage,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND);
            meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, modifier);
        }
        meta.setLore(List.of("§7Your assigned weapon.", "§7Kills: §e" + level,
            "§7Bonus damage: §c+" + String.format(Locale.US, "%.1f", damage),
            "§8Weapon Traits SMP"));
        item.setItemMeta(meta);
        return item;
    }

    private boolean isTraitWeapon(ItemStack item) {
        return item != null && item.hasItemMeta() &&
            item.getItemMeta().getPersistentDataContainer().has(weaponKey, PersistentDataType.STRING);
    }
    private boolean hasTraitWeapon(Player p) {
        for (ItemStack item : p.getInventory().getContents()) if (isTraitWeapon(item)) return true;
        return false;
    }
    private Weapon getWeapon(Player p) {
        String name = getConfig().getString("players." + p.getUniqueId() + ".weapon");
        if (name == null) return null;
        try { return Weapon.valueOf(name); } catch (IllegalArgumentException ex) { return null; }
    }
    private int getLevel(Player p) { return getConfig().getInt("players." + p.getUniqueId() + ".level", 0); }
    private void setWeapon(Player p, Weapon w) { getConfig().set("players." + p.getUniqueId() + ".weapon", w.name()); saveConfig(); }
    private void setLevel(Player p, int level) { getConfig().set("players." + p.getUniqueId() + ".level", level); saveConfig(); }
}