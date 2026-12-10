package fr.moussax.blightedSMP.content.equipment.abilities;

import fr.moussax.bedrock.utils.ItemBuilder;
import fr.moussax.bedrock.utils.debug.Log;
import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.items.abilities.AbilityTrigger;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import fr.moussax.blightedSMP.engine.player.PlayerItemRecovery;
import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;

import static fr.moussax.blightedSMP.engine.player.PlayerItemRecovery.BONEMERANG_THROW_ID;

public final class BonemerangAbility implements ItemAbility<PlayerInteractEvent>, Listener {

    private static final int OUTBOUND_TICKS = 13;
    private static final int MAX_RETURN_TICKS = 22;
    private static final double OUTBOUND_SPEED = 1.15;
    private static final double RETURN_BASE_SPEED = 1.25;
    private static final double RETURN_ACCELERATION = 0.04;
    private static final double MAX_RETURN_SPEED = 2.2;
    private static final double RETURN_STEERING = 0.35;
    private static final double CATCH_DISTANCE = 1.6;
    private static final double CATCH_DISTANCE_SQUARED = CATCH_DISTANCE * CATCH_DISTANCE;
    private static final double COLLISION_RADIUS = 1.05;

    private static final double OUTBOUND_DAMAGE = 10.0;
    private static final double RETURN_DAMAGE = 6.0;
    private static final long THROW_INTERVAL_MILLIS = 600L;

    private static final double LAUNCH_EYE_DROP = 0.25;
    private static final double CATCH_HEIGHT_OFFSET = 1.15;
    private static final int FLIGHT_PERIOD_TICKS = 1;
    private static final float PROJECTILE_SCALE = 1.1f;
    private static final float FLAT_ROTATION_RADIANS = (float) Math.toRadians(90.0);
    private static final float SPIN_RADIANS_PER_TICK = (float) Math.toRadians(60.0);

    private static final Particle.DustOptions BONE_DUST = new Particle.DustOptions(Color.fromRGB(0xEFECE6), 0.6f);
    private static final Particle.DustOptions RETURN_DUST = new Particle.DustOptions(Color.fromRGB(0xD8D2C5), 0.55f);

    private final Map<UUID, Long> lastThrowTime = new HashMap<>();
    private final Map<UUID, BonemerangFlight> activeThrows = new HashMap<>();

    @Override
    public @NonNull String getName() {
        return "Swing";
    }

    @Override
    public @NonNull AbilityTrigger getTrigger() {
        return AbilityTrigger.RIGHT_CLICK;
    }

    @Override
    public String[] getDescription() {
        return new String[]{
                "Throw the bone forward, slicing",
                "through foes for §c10 §7damage and",
                "§c6 §7damage on its return."
        };
    }

    @Override
    public boolean triggerAbility(@NonNull BlightedPlayer blightedPlayer, @NonNull PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return false;

        var player = blightedPlayer.getPlayer();
        var now = System.currentTimeMillis();
        if (now - lastThrowTime.getOrDefault(player.getUniqueId(), 0L) < THROW_INTERVAL_MILLIS) return false;

        var hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != Material.BONE) return false;

        lastThrowTime.put(player.getUniqueId(), now);

        var throwId = UUID.randomUUID();
        var singleBone = hand.clone();
        singleBone.setAmount(1);

        var placeholder = createPlaceholder(throwId);
        var recovery = new PlayerItemRecovery(player);
        try {
            recovery.retainBonemerangThrow(throwId, singleBone);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot record Bonemerang throw " + throwId, failure);
        }

        if (hand.getAmount() > 1) {
            hand.setAmount(hand.getAmount() - 1);
            if (!player.getInventory().addItem(placeholder).isEmpty()) {
                hand.setAmount(hand.getAmount() + 1);
                recovery.cancelBonemerangThrow(throwId);
                return false;
            }
        } else {
            player.getInventory().setItemInMainHand(placeholder);
        }

        launchProjectile(player, throwId, singleBone);
        return true;
    }

    private ItemStack createPlaceholder(UUID throwId) {
        assert BONEMERANG_THROW_ID != null;
        return ItemBuilder.of(Material.IRON_NUGGET)
                .setDisplayName("§7Bonemerang (Thrown)")
                .setPersistentData(BONEMERANG_THROW_ID, PersistentDataType.STRING, throwId.toString())
                .toItemStack();
    }

    private void launchProjectile(Player player, UUID throwId, ItemStack original) {
        var world = player.getWorld();
        var origin = player.getEyeLocation().subtract(0, LAUNCH_EYE_DROP, 0);
        var direction = origin.getDirection().normalize();

        var projectile = world.spawn(origin, ItemDisplay.class, display -> {
            display.setItemStack(original);
            display.setPersistent(false);
            display.setBillboard(Display.Billboard.FIXED);
            display.setTeleportDuration(FLIGHT_PERIOD_TICKS);
            display.setInterpolationDuration(FLIGHT_PERIOD_TICKS);
            display.setTransformation(spinTransformation(0f));
        });

        world.playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);
        world.playSound(origin, Sound.BLOCK_BONE_BLOCK_BREAK, 1.0f, 1.7f);

        var flight = new BonemerangFlight(player.getUniqueId(), throwId, projectile, direction);
        flight.runTaskTimer(BlightedSMP.getInstance(), FLIGHT_PERIOD_TICKS, FLIGHT_PERIOD_TICKS);
        activeThrows.put(throwId, flight);
    }

    private static Transformation spinTransformation(float spinRadians) {
        return new Transformation(
                new Vector3f(),
                new AxisAngle4f(FLAT_ROTATION_RADIANS, 1f, 0f, 0f),
                new Vector3f(PROJECTILE_SCALE),
                new AxisAngle4f(spinRadians, 0f, 0f, 1f)
        );
    }

    @EventHandler
    public void onPlaceholderDrop(PlayerDropItemEvent event) {
        var recovery = new PlayerItemRecovery(event.getPlayer());
        if (recovery.hasPendingBonemerangThrow(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlaceholderClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (new PlayerItemRecovery(player).hasPendingBonemerangThrow(event.getCurrentItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        var player = event.getPlayer();
        lastThrowTime.remove(player.getUniqueId());
        for (var flight : List.copyOf(activeThrows.values())) {
            if (flight.ownerId.equals(player.getUniqueId())) flight.finish(player);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        var recovery = new PlayerItemRecovery(event.getEntity());
        event.getDrops().removeIf(recovery::hasPendingBonemerangThrow);
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin() != BlightedSMP.getInstance()) return;
        for (var flight : List.copyOf(activeThrows.values())) {
            flight.finish(Bukkit.getPlayer(flight.ownerId));
        }
    }

    private final class BonemerangFlight extends BukkitRunnable {

        private final UUID ownerId;
        private final UUID throwId;
        private final ItemDisplay projectile;
        private final Vector direction;
        private final Vector velocity;
        private final Set<UUID> hitEntities = new HashSet<>();
        private int tick;
        private int returnStartTick;
        private boolean isReturning;

        private BonemerangFlight(UUID ownerId, UUID throwId, ItemDisplay projectile, Vector direction) {
            this.ownerId = ownerId;
            this.throwId = throwId;
            this.projectile = projectile;
            this.direction = direction;
            this.velocity = direction.clone().multiply(OUTBOUND_SPEED);
        }

        @Override
        public void run() {
            tick++;

            var owner = Bukkit.getPlayer(ownerId);
            var isFlightAborted = owner == null || owner.isDead() || !projectile.isValid()
                    || !owner.getWorld().equals(projectile.getWorld());
            if (isFlightAborted) {
                finish(owner);
                return;
            }

            var location = projectile.getLocation();
            if (!isReturning) {
                startReturnOnWallOrRange(location);
            }

            var catchPoint = owner.getLocation().add(0, CATCH_HEIGHT_OFFSET, 0);
            if (isReturning && isCaught(location, catchPoint)) {
                projectile.getWorld().playSound(catchPoint, Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.2f);
                finish(owner);
                return;
            }

            if (isReturning) {
                steerTowards(location, catchPoint);
            }
            advance(location.add(velocity), owner);
        }

        private void startReturnOnWallOrRange(Location location) {
            var world = projectile.getWorld();
            var wallHit = world.rayTraceBlocks(location, direction, OUTBOUND_SPEED, FluidCollisionMode.NEVER, true);
            if (wallHit != null) {
                world.spawnParticle(Particle.BLOCK, wallHit.getHitPosition().toLocation(world), 6, 0.12, 0.12, 0.12,
                        Material.BONE_BLOCK.createBlockData());
                world.playSound(location, Sound.BLOCK_BONE_BLOCK_HIT, 1.0f, 1.3f);
                velocity.zero();
                startReturn();
                return;
            }

            if (tick > OUTBOUND_TICKS) {
                startReturn();
            }
        }

        private void startReturn() {
            isReturning = true;
            returnStartTick = tick;
            hitEntities.clear();
        }

        private boolean isCaught(Location location, Location catchPoint) {
            var hasTimedOut = tick - returnStartTick >= MAX_RETURN_TICKS;
            return hasTimedOut || location.distanceSquared(catchPoint) <= CATCH_DISTANCE_SQUARED;
        }

        private void steerTowards(Location location, Location catchPoint) {
            var toCatchPoint = catchPoint.toVector().subtract(location.toVector());
            var distance = toCatchPoint.length();
            var ramp = RETURN_BASE_SPEED + (tick - returnStartTick) * RETURN_ACCELERATION;
            var speed = Math.min(Math.min(MAX_RETURN_SPEED, ramp), distance);
            var wanted = toCatchPoint.multiply(speed / distance);
            velocity.multiply(1.0 - RETURN_STEERING).add(wanted.multiply(RETURN_STEERING));
        }

        private void advance(Location nextLocation, Player owner) {
            projectile.teleport(nextLocation);
            projectile.setTransformation(spinTransformation(SPIN_RADIANS_PER_TICK * tick));
            projectile.setInterpolationDelay(0);
            damageNearbyEntities(nextLocation, owner);
            spawnTrailParticles(nextLocation);
        }

        private void damageNearbyEntities(Location location, Player owner) {
            var world = projectile.getWorld();
            var damage = isReturning ? RETURN_DAMAGE : OUTBOUND_DAMAGE;

            for (var entity : world.getNearbyEntities(location, COLLISION_RADIUS, COLLISION_RADIUS, COLLISION_RADIUS)) {
                if (!(entity instanceof LivingEntity target) || target.equals(owner) || target.isDead()) continue;
                if (!hitEntities.add(target.getUniqueId())) continue;

                target.damage(damage, owner);
                world.spawnParticle(Particle.CRIT, target.getLocation().add(0, 1.0, 0), 4, 0.15, 0.15, 0.15, 0.02);
                world.spawnParticle(Particle.SWEEP_ATTACK, target.getLocation().add(0, 1.0, 0), 1, 0.0, 0.0, 0.0, 0.0);
                world.playSound(location, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.75f, 1.35f);
            }
        }

        private void spawnTrailParticles(Location location) {
            if (tick % 2 != 0) return;
            var world = projectile.getWorld();
            world.spawnParticle(Particle.DUST, location, 1, 0.04, 0.02, 0.04, 0.0, isReturning ? RETURN_DUST : BONE_DUST);
            if (isReturning && tick % 6 == 0) {
                world.spawnParticle(Particle.CRIT, location, 1, 0.05, 0.05, 0.05, 0.01);
            }
        }

        private void finish(@Nullable Player owner) {
            projectile.remove();
            cancel();
            activeThrows.remove(throwId);
            if (owner == null || owner.isDead()) return;

            try {
                if (!new PlayerItemRecovery(owner).returnBonemerangThrow(throwId)) {
                    owner.sendMessage("§eMake room in your inventory and rejoin to recover your Bonemerang.");
                }
            } catch (IOException failure) {
                Log.warn("Bonemerang", "Could not return Bonemerang throw " + throwId + " for " + ownerId + ": " + failure.getMessage());
            }
        }
    }
}
