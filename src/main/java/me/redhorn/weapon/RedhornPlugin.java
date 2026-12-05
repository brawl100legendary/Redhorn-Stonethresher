
package me.redhorn.weapon;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RedhornPlugin extends org.bukkit.plugin.java.JavaPlugin
        implements Listener, CommandExecutor {

    private NamespacedKey weaponKey;

    private final Map<UUID, Long> ruptureCooldown = new HashMap<>();
    private final Map<UUID, Long> harvestCooldown = new HashMap<>();

    private static final long RUPTURE_CD = 14_000L;
    private static final long HARVEST_CD = 18_000L;

    private static final double RUPTURE_DAMAGE = 6.0;
    private static final double HARVEST_DAMAGE = 8.0;

    private static final double RUPTURE_RANGE = 8.0;
    private static final double RUPTURE_WIDTH = 1.5;

    private static final double HARVEST_RADIUS = 3.5;
    private static final double MAX_LIFESTEAL = 9.0;

    private static final Color REDHORN_COLOR =
            Color.fromRGB(180, 20, 30);

    @Override
    public void onEnable() {

        weaponKey = new NamespacedKey(this, "juggernaut_weapon");

        getServer().getPluginManager().registerEvents(this, this);

        if (getCommand("redhorn") != null) {
            getCommand("redhorn").setExecutor(this);
        }

        getLogger().info("Redhorn Stonethresher enabled!");
    }

    @Override
    public void onDisable() {
        ruptureCooldown.clear();
        harvestCooldown.clear();
    }

    // =====================================================
    // ITEM CREATION
    // =====================================================

    public ItemStack createRedhorn() {

        ItemStack item = new ItemStack(Material.NETHERITE_AXE);

        ItemMeta meta = item.getItemMeta();

        meta.displayName(
                Component.text("Redhorn Stonethresher")
                        .color(NamedTextColor.RED)
                        .decorate(TextDecoration.BOLD)
                        .decoration(TextDecoration.ITALIC, false)
        );

        meta.setUnbreakable(true);

        meta.addEnchant(
                Enchantment.FIRE_ASPECT,
                3,
                true
        );

        meta.getPersistentDataContainer().set(
                weaponKey,
                PersistentDataType.BYTE,
                (byte) 1
        );

        // Unique attribute modifiers for Paper 1.21+

        Multimap<Attribute, AttributeModifier> attributes =
                HashMultimap.create();

        attributes.put(
                Attribute.ATTACK_DAMAGE,
                new AttributeModifier(
                        new NamespacedKey(this, "redhorn_damage"),
                        11.5,
                        AttributeModifier.Operation.ADD_NUMBER,
                        org.bukkit.inventory.EquipmentSlotGroup.MAINHAND
                )
        );

        attributes.put(
                Attribute.ATTACK_SPEED,
                new AttributeModifier(
                        new NamespacedKey(this, "redhorn_speed"),
                        -2.45,
                        AttributeModifier.Operation.ADD_NUMBER,
                        org.bukkit.inventory.EquipmentSlotGroup.MAINHAND
                )
        );

        // Replaces the default item attribute modifiers.
        // This prevents the vanilla netherite axe modifiers
        // from being added a second time.

        meta.setAttributeModifiers(attributes);

        meta.addItemFlags(
                ItemFlag.HIDE_ATTRIBUTES,
                ItemFlag.HIDE_UNBREAKABLE
        );

        meta.lore(createLore());

        item.setItemMeta(meta);

        return item;
    }

    private java.util.List<Component> createLore() {

        return java.util.List.of(

                Component.text("✦ Алый Рог Разлома ✦")
                        .color(NamedTextColor.GOLD)
                        .decorate(TextDecoration.BOLD)
                        .decoration(TextDecoration.ITALIC, false),

                gray("«Клинок, выкованный в пепле подземных разломов.»"),

                gray("«Один его взмах раскалывает щиты и землю.»"),

                Component.empty(),

                Component.text("✦ Особенности клинка:")
                        .color(NamedTextColor.GOLD)
                        .decoration(TextDecoration.ITALIC, false),

                lightGray("▸ Бьёт со скоростью меча, но пробивает щиты"),

                lightGray("▸ Заговор огня III • Нерушимый"),

                Component.empty(),

                Component.text("⚡ [Shift + ПКМ] — Багровый Разлом")
                        .color(NamedTextColor.RED)
                        .decoration(TextDecoration.ITALIC, false),

                lightGray("Пускает огненную волну (8 бл.), поджигает"),

                lightGray("и замедляет врагов. (КД: 14 сек.)"),

                Component.empty(),

                Component.text("🔥 [Shift + ЛКМ] — Кровавая Жатва")
                        .color(NamedTextColor.DARK_RED)
                        .decoration(TextDecoration.ITALIC, false),

                lightGray("Рывок с круговым ударом: ломает щиты"),

                lightGray("и вампирит здоровье. (КД: 18 сек.)")
        );
    }

    private Component gray(String text) {
        return Component.text(text)
                .color(NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    private Component lightGray(String text) {
        return Component.text(text)
                .color(NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    // =====================================================
    // ITEM VALIDATION
    // =====================================================

    public boolean isRedhorn(ItemStack item) {

        if (item == null || item.getType() != Material.NETHERITE_AXE) {
            return false;
        }

        if (!item.hasItemMeta()) {
            return false;
        }

        Byte value = item.getItemMeta()
                .getPersistentDataContainer()
                .get(weaponKey, PersistentDataType.BYTE);

        return value != null && value == (byte) 1;
    }

    // =====================================================
    // INTERACTION LISTENER
    // =====================================================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {

        Player player = event.getPlayer();

        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        if (!isRedhorn(event.getItem())) {
            return;
        }

        if (!player.isSneaking()) {
            return;
        }

        Action action = event.getAction();

        if (action == Action.RIGHT_CLICK_AIR
                || action == Action.RIGHT_CLICK_BLOCK) {

            event.setCancelled(true);
            castRupture(player);

        } else if (action == Action.LEFT_CLICK_AIR
                || action == Action.LEFT_CLICK_BLOCK) {

            event.setCancelled(true);
            castHarvest(player);
        }
    }

    // =====================================================
    // COOLDOWN SYSTEM
    // =====================================================

    private boolean checkCooldown(
            Player player,
            Map<UUID, Long> cooldowns,
            long cooldown
    ) {

        long now = System.currentTimeMillis();

        Long lastUse = cooldowns.get(player.getUniqueId());

        if (lastUse == null) {
            return true;
        }

        long remaining = cooldown - (now - lastUse);

        if (remaining > 0) {

            double seconds = remaining / 1000.0;

            player.sendActionBar(
                    Component.text(
                            "⌛ Перезарядка: "
                                    + String.format("%.1f", seconds)
                                    + " сек."
                    ).color(NamedTextColor.RED)
            );

            return false;
        }

        return true;
    }

    private void startCooldown(
            Player player,
            Map<UUID, Long> cooldowns
    ) {

        cooldowns.put(
                player.getUniqueId(),
                System.currentTimeMillis()
        );
    }

    // =====================================================
    // ALLY DETECTION
    // =====================================================

    private boolean isAlly(Player owner, LivingEntity target) {

        if (!(target instanceof Player targetPlayer)) {
            return false;
        }

        Team ownerTeam = Bukkit.getScoreboardManager()
                .getMainScoreboard()
                .getEntryTeam(owner.getName());

        Team targetTeam = Bukkit.getScoreboardManager()
                .getMainScoreboard()
                .getEntryTeam(targetPlayer.getName());

        return ownerTeam != null
                && targetTeam != null
                && ownerTeam.equals(targetTeam);
    }

    // =====================================================
    // ABILITY 1: CRIMSON RUPTURE
    // =====================================================

    private void castRupture(Player player) {

        if (!checkCooldown(
                player,
                ruptureCooldown,
                RUPTURE_CD
        )) {
            return;
        }

        startCooldown(player, ruptureCooldown);

        World world = player.getWorld();

        Location origin = player.getEyeLocation();

        Vector direction = origin.getDirection().normalize();

        Particle.DustOptions dust =
                new Particle.DustOptions(
                        REDHORN_COLOR,
                        1.4f
                );

        // Visual wave

        for (double distance = 0.5;
             distance <= RUPTURE_RANGE;
             distance += 0.5) {

            Location point = origin.clone()
                    .add(direction.clone().multiply(distance));

            world.spawnParticle(
                    Particle.DUST,
                    point,
                    5,
                    0.35,
                    0.25,
                    0.35,
                    dust
            );

            world.spawnParticle(
                    Particle.FLAME,
                    point,
                    3,
                    0.25,
                    0.2,
                    0.25,
                    0.01
            );
        }

        world.playSound(
                player.getLocation(),
                Sound.ENTITY_GENERIC_EXPLODE,
                1.0f,
                0.8f
        );

        world.playSound(
                player.getLocation(),
                Sound.BLOCK_ANVIL_LAND,
                0.7f,
                1.2f
        );

        // Find entities inside the directional wave.

        for (Entity entity : world.getNearbyEntities(
                player.getBoundingBox().expand(9, 4, 9)
        )) {

            if (!(entity instanceof LivingEntity target)) {
                continue;
            }

            if (target.equals(player) || !target.isValid()
                    || target.isDead()) {
                continue;
            }

            if (isAlly(player, target)) {
                continue;
            }

            Location targetLocation = target.getLocation()
                    .add(0, target.getHeight() / 2.0, 0);

            Vector toTarget = targetLocation.toVector()
                    .subtract(origin.toVector());

            double forwardDistance = toTarget.dot(direction);

            if (forwardDistance < 0
                    || forwardDistance > RUPTURE_RANGE) {
                continue;
            }

            Vector closestPoint = direction.clone()
                    .multiply(forwardDistance);

            double perpendicularDistance = toTarget
                    .subtract(closestPoint)
                    .length();

            if (perpendicularDistance > RUPTURE_WIDTH) {
                continue;
            }

            // Damage

            target.damage(RUPTURE_DAMAGE, player);

            // Fire

            target.setFireTicks(100);

            // Knock-up

            Vector velocity = target.getVelocity().clone();

            velocity.setY(0.35);

            target.setVelocity(velocity);

            // Slowness II

            target.addPotionEffect(
                    new PotionEffect(
                            PotionEffectType.SLOWNESS,
                            60,
                            1,
                            false,
                            true,
                            true
                    )
            );

            world.spawnParticle(
                    Particle.DAMAGE_INDICATOR,
                    targetLocation,
                    8,
                    0.3,
                    0.4,
                    0.3,
                    0.1
            );

            world.spawnParticle(
                    Particle.FLAME,
                    targetLocation,
                    12,
                    0.3,
                    0.4,
                    0.3,
                    0.02
            );
        }

        player.sendActionBar(
                Component.text("⚡ БАГРОВЫЙ РАЗЛОМ!")
                        .color(NamedTextColor.RED)
                        .decorate(TextDecoration.BOLD)
        );
    }

    // =====================================================
    // ABILITY 2: BLOOD HARVEST
    // =====================================================

    private void castHarvest(Player player) {

        if (!checkCooldown(
                player,
                harvestCooldown,
                HARVEST_CD
        )) {
            return;
        }

        startCooldown(player, harvestCooldown);

        World world = player.getWorld();

        Vector direction = player.getLocation()
                .getDirection()
                .setY(0)
                .normalize();

        // Forward dash

        Vector velocity = direction.clone()
                .multiply(1.35);

        velocity.setY(0.25);

        player.setVelocity(velocity);

        player.setFallDistance(0);

        player.sendActionBar(
                Component.text("🔥 КРОВАВАЯ ЖАТВА!")
                        .color(NamedTextColor.DARK_RED)
                        .decorate(TextDecoration.BOLD)
        );

        // Strike after the dash has started.

        Bukkit.getScheduler().runTaskLater(
                this,
                () -> {

                    if (!player.isOnline() || player.isDead()) {
                        return;
                    }

                    Location center = player.getLocation();

                    world.spawnParticle(
                            Particle.SWEEP_ATTACK,
                            center.clone().add(0, 1, 0),
                            12,
                            1.2,
                            0.5,
                            1.2,
                            0
                    );

                    world.spawnParticle(
                            Particle.DAMAGE_INDICATOR,
                            center.clone().add(0, 1, 0),
                            15,
                            1.2,
                            0.5,
                            1.2,
                            0.1
                    );

                    world.spawnParticle(
                            Particle.DUST,
                            center.clone().add(0, 1, 0),
                            30,
                            1.3,
                            0.5,
                            1.3,
                            new Particle.DustOptions(
                                    REDHORN_COLOR,
                                    1.5f
                            )
                    );

                    world.playSound(
                            center,
                            Sound.ENTITY_PLAYER_ATTACK_SWEEP,
                            1.5f,
                            0.7f
                    );

                    double healed = 0;

                    for (Entity entity : world.getNearbyEntities(
                            center,
                            HARVEST_RADIUS,
                            HARVEST_RADIUS,
                            HARVEST_RADIUS
                    )) {

                        if (!(entity instanceof LivingEntity target)) {
                            continue;
                        }

                        if (target.equals(player)
                                || target.isDead()
                                || !target.isValid()) {
                            continue;
                        }

                        if (isAlly(player, target)) {
                            continue;
                        }

                        // Deal damage

                        target.damage(HARVEST_DAMAGE, player);

                        // Shield disable

                        if (target instanceof Player targetPlayer
                                && targetPlayer.isBlocking()) {

                            targetPlayer.setCooldown(
                                    Material.SHIELD,
                                    100
                            );
                        }

                        // Lifesteal: maximum +9 HP.

                        if (healed < MAX_LIFESTEAL) {
                            healed = Math.min(
                                    MAX_LIFESTEAL,
                                    healed + 3.0
                            );
                        }
                    }

                    // Restore health, respecting maximum health.

                    if (healed > 0) {

                        var maxHealthAttribute =
                                player.getAttribute(Attribute.MAX_HEALTH);

                        if (maxHealthAttribute != null) {

                            double maxHealth =
                                    maxHealthAttribute.getValue();

                            player.setHealth(
                                    Math.min(
                                            maxHealth,
                                            player.getHealth() + healed
                                    )
                            );
                        }
                    }

                    player.getWorld().spawnParticle(
                            Particle.HEART,
                            player.getLocation().add(0, 1.5, 0),
                            5,
                            0.4,
                            0.3,
                            0.4,
                            0
                    );

                },
                2L
        );
    }

    // ==========================================
        }}
