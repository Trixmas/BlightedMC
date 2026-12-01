package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.bedrock.display.DisplayPose;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.items.BlightedItem;
import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class BubbleShieldComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_BUBBLE_SHIELD";
    private static final int RECHARGE_TICKS = 120;
    private static final int REFORM_TELL_TICKS = 10;
    private static final float SHIELD_SCALE = 1.35f;
    private static final float SPAWN_SCALE = 0.05f;
    private static final double ORBIT_ANGULAR_STEP_DEGREES = 6.5;
    private static final double BOB_AMPLITUDE = 0.08;
    private static final double SHIELD_YAW_OFFSET = Math.PI / 2.0;
    private static final Color SOUL_CYAN = Color.fromRGB(0, 229, 255);
    private static final Particle.DustTransition SHIELD_FLASH =
            new Particle.DustTransition(Color.fromRGB(210, 255, 255), Color.fromRGB(0, 220, 220), 1.05f);
    private static final ItemStack SHIELD_ICON = new ItemStack(Material.SHIELD);

    private final double capacity;
    private final int maxShields;
    private final List<ItemDisplay> activeShields = new ArrayList<>();
    private double remaining;
    private int rechargeAt;
    private int orbitStartTick;
    private Location lastAnchor;

    public BubbleShieldComponent(int tier) {
        super(ID, tier);
        capacity = 15.0 * this.tier;
        maxShields = 2 + this.tier;
    }

    @Override
    public void onInit(LivingEntity entity) {
        activate(entity);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        clearDisplays();
        remaining = 0;
        rechargeAt = 0;
        orbitStartTick = 0;
        lastAnchor = null;
    }

    @Override
    public void onTick(BlightedEntity owner) {
        var entity = owner.getEntity();
        recharge(entity);
        if (remaining <= 0) {
            if (!activeShields.isEmpty()) clearDisplays();
            if (rechargeAt != 0 && rechargeAt - entity.getTicksLived() <= REFORM_TELL_TICKS) showReformPull(entity);
            return;
        }

        syncShieldCount(entity, false);
        updateOrbit(entity, false);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        recharge(owner.getEntity());
        if (remaining > 0 && BlightedItem.fromItemStack(attackingWeapon(event)) != null) {
            event.setDamage(2.0 * event.getDamage());
        }
    }

    @Override
    public void absorbDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (remaining <= 0 || event.getFinalDamage() <= 0) return;

        var entity = owner.getEntity();
        var previousCount = shieldCount();
        var damage = event.getDamage();
        var absorbed = Math.min(remaining, damage);
        remaining -= absorbed;
        event.setDamage(damage - absorbed);

        var world = entity.getWorld();
        var center = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
        var towardImpact = impactDirection(center, event);
        var isCounter = BlightedItem.fromItemStack(attackingWeapon(event)) != null;

        if (remaining > 0) {
            var currentCount = shieldCount();
            syncShieldCount(entity, true);
            if (currentCount < previousCount) {
                var brokenPos = shieldPosition(entity, currentCount);
                world.playSound(brokenPos, Sound.BLOCK_SCULK_BREAK, 1.05f, 0.75f);
                world.playSound(brokenPos, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.0f, 0.65f);
                if (isCounter) {
                    world.playSound(brokenPos, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 0.85f, 1.15f);
                }
                return;
            }

            var impact = center.clone().add(towardImpact.clone().multiply(orbitRadius(entity)));
            var strain = 1.0f - (float) (remaining / capacity);
            world.playSound(impact, Sound.BLOCK_SCULK_CHARGE, 0.95f, 0.70f + strain * 0.25f);
            world.playSound(impact, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.90f, 0.85f + strain * 0.25f);

            world.spawnParticle(Particle.SCULK_CHARGE_POP, impact, 3, 0.08, 0.08, 0.08, 0.02);
            world.spawnParticle(Particle.GLOW_SQUID_INK, impact, 3, 0.08, 0.08, 0.08, 0.02);
            if (towardImpact.lengthSquared() > 0) {
                world.spawnParticle(Particle.SCULK_SOUL, impact, 0,
                        towardImpact.getX(), towardImpact.getY() + 0.15, towardImpact.getZ(), 0.12);
            }

            if (isCounter) {
                world.playSound(impact, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.95f, 0.65f);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, impact, 6, 0.14, 0.14, 0.14, 0, SHIELD_FLASH);
            }
            return;
        }

        clearDisplays();
        rechargeAt = entity.getTicksLived() + RECHARGE_TICKS;

        var ringCenter = entity.getLocation().add(0, entity.getHeight() * 0.52, 0);
        var ringRadius = orbitRadius(entity);
        for (var point = 0; point < 12; point++) {
            var angle = point * Math.TAU / 12;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var ringPos = ringCenter.clone().add(ringRadius * horizontal, 0, ringRadius * depth);
            world.spawnParticle(Particle.SCULK_SOUL, ringPos, 0, horizontal, 0.05, depth, 0.15);
            if (point % 2 == 0) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ringPos, 1, 0, 0, 0, 0, SHIELD_FLASH);
            }
        }
        world.spawnParticle(Particle.GLOW_SQUID_INK, ringCenter, 10, 0.22, 0.18, 0.22, 0.03);

        world.playSound(center, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.15f, 0.55f);
        world.playSound(center, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.05f, 0.70f);
        world.playSound(center, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.55f, 0.55f);

        var stagger = towardImpact.setY(0);
        if (stagger.lengthSquared() == 0) {
            center.setPitch(0);
            stagger = center.getDirection();
        }
        entity.setVelocity(stagger.normalize().multiply(-0.35));
    }

    private void recharge(LivingEntity entity) {
        if (remaining > 0 || rechargeAt == 0 || entity.getTicksLived() < rechargeAt) return;

        rechargeAt = 0;
        activate(entity);
        var center = entity.getLocation().add(0, entity.getHeight() * 0.52, 0);
        var world = entity.getWorld();
        world.playSound(center, Sound.BLOCK_SCULK_CHARGE, 1.05f, 0.60f);
        world.playSound(center, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.05f, 0.80f);
        world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.90f, 0.75f);

        for (var index = 0; index < maxShields; index++) {
            var position = shieldPosition(entity, index);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, position, 4, 0.10, 0.10, 0.10, 0.02);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, position, 3, 0.08, 0.08, 0.08, 0, SHIELD_FLASH);
        }
    }

    private void showReformPull(LivingEntity entity) {
        var center = entity.getLocation().add(0, entity.getHeight() * 0.52, 0);
        var world = entity.getWorld();
        var ticksUntilReform = rechargeAt - entity.getTicksLived();
        var radius = orbitRadius(entity) + 0.65 * ticksUntilReform / REFORM_TELL_TICKS;

        if (ticksUntilReform == REFORM_TELL_TICKS) {
            world.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.75f, 1.35f);
        }

        for (var index = 0; index < maxShields; index++) {
            var angle = index * Math.TAU / maxShields;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var origin = center.clone().add(radius * horizontal, 0, radius * depth);
            world.spawnParticle(Particle.SCULK_SOUL, origin, 0, -horizontal, 0, -depth, 0.15);
            world.spawnParticle(Particle.GLOW_SQUID_INK, origin, 0, -horizontal, 0, -depth, 0.12);
        }
    }

    // Full (re)start: refills the shield and resets the orbit phase, so every spawn uses the same initial angles.
    private void activate(LivingEntity entity) {
        remaining = capacity;
        orbitStartTick = entity.getTicksLived();
        syncShieldCount(entity, false);
        updateOrbit(entity, true);
    }

    private int shieldCount() {
        if (remaining <= 0) return 0;
        return Math.max(1, (int) Math.ceil((remaining / capacity) * maxShields));
    }

    private void syncShieldCount(LivingEntity entity, boolean shatterRemoved) {
        var world = entity.getWorld();
        activeShields.removeIf(display -> {
            if (display.isValid() && display.getWorld().equals(world)) return false;
            if (display.isValid()) display.remove();
            return true;
        });

        var targetCount = shieldCount();

        while (activeShields.size() > targetCount) {
            var removed = activeShields.removeLast();
            if (shatterRemoved) {
                var position = shieldPosition(entity, activeShields.size());
                var center = entity.getLocation().add(0, entity.getHeight() * 0.52, 0);
                var outward = position.toVector().subtract(center.toVector()).normalize();
                for (var shard = 0; shard < 3; shard++) {
                    var spreadY = (shard - 1) * 0.18;
                    world.spawnParticle(Particle.SCULK_SOUL, position, 0,
                            outward.getX(), outward.getY() + spreadY, outward.getZ(), 0.14);
                }
                world.spawnParticle(Particle.GLOW_SQUID_INK, position, 4, 0.10, 0.12, 0.10, 0.02);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, position, 5, 0.12, 0.15, 0.12, 0, SHIELD_FLASH);
            }
            removed.remove();
        }

        if (activeShields.size() >= targetCount) return;

        var anchor = entity.getLocation();
        lastAnchor = anchor.clone();
        var interval = BlightedEntity.COMPONENT_TICK_INTERVAL;
        while (activeShields.size() < targetCount) {
            var initialPose = computePose(entity, activeShields.size(), SPAWN_SCALE, 0);
            var spawned = world.spawn(anchor, ItemDisplay.class, display -> {
                display.setItemStack(SHIELD_ICON);
                display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                display.setBrightness(new Display.Brightness(15, 15));
                display.setGlowing(true);
                display.setGlowColorOverride(SOUL_CYAN);
                display.setPersistent(false);
                display.setTeleportDuration(interval);
                initialPose.applyTo(display, 0);
            });
            activeShields.add(spawned);
        }
    }

    private void updateOrbit(LivingEntity entity, boolean snapAnchor) {
        if (activeShields.isEmpty()) return;

        var anchor = entity.getLocation();
        var moved = snapAnchor || lastAnchor == null || !Objects.requireNonNull(lastAnchor.getWorld()).equals(anchor.getWorld())
                || lastAnchor.distanceSquared(anchor) > 0.0001;
        if (moved) {
            lastAnchor = anchor.clone();
        }

        var interval = BlightedEntity.COMPONENT_TICK_INTERVAL;

        for (var index = 0; index < activeShields.size(); index++) {
            var display = activeShields.get(index);
            if (!display.isValid()) continue;

            if (moved) {
                display.teleport(lastAnchor);
            }
            // The client interpolates over `interval` ticks, so aim at where the shield must be when it ends.
            computePose(entity, index, SHIELD_SCALE, interval).applyTo(display, interval);
        }
    }

    // Slots are fixed on maxShields, so a shield never changes angle when its neighbors break or respawn.
    private double orbitAngle(LivingEntity entity, int index, int leadTicks) {
        var ticks = entity.getTicksLived() - orbitStartTick + leadTicks;
        return Math.toRadians(ticks * ORBIT_ANGULAR_STEP_DEGREES) + index * Math.TAU / maxShields;
    }

    private Vector3f orbitOffset(LivingEntity entity, int index, int leadTicks) {
        var angle = orbitAngle(entity, index, leadTicks);
        var ticks = entity.getTicksLived() - orbitStartTick + leadTicks;
        var radius = orbitRadius(entity);
        var height = entity.getHeight() * 0.52 + Math.sin(angle * 2.0 + ticks * 0.1) * BOB_AMPLITUDE;
        return new Vector3f((float) (Math.cos(angle) * radius), (float) height, (float) (Math.sin(angle) * radius));
    }

    private DisplayPose computePose(LivingEntity entity, int index, float scale, int leadTicks) {
        var angle = orbitAngle(entity, index, leadTicks);
        var rotation = new Quaternionf().rotateY((float) (-angle + SHIELD_YAW_OFFSET));
        return DisplayPose.of(orbitOffset(entity, index, leadTicks), rotation, scale);
    }

    private Location shieldPosition(LivingEntity entity, int index) {
        var offset = orbitOffset(entity, index, 0);
        return entity.getLocation().add(offset.x(), offset.y(), offset.z());
    }

    private void clearDisplays() {
        for (var display : activeShields) {
            if (display.isValid()) display.remove();
        }
        activeShields.clear();
    }

    private Vector impactDirection(Location center, EntityDamageEvent event) {
        var source = event.getDamageSource();
        var damager = source.getDirectEntity();
        if (damager != null && damager.getWorld().equals(center.getWorld())) {
            var offset = damager.getBoundingBox().getCenter().subtract(center.toVector());
            if (offset.lengthSquared() > 0) return offset.normalize();
        }

        var origin = source.getSourceLocation();
        if (origin == null || !Objects.equals(origin.getWorld(), center.getWorld())) return new Vector();

        var offset = origin.toVector().subtract(center.toVector());
        return offset.lengthSquared() == 0 ? offset : offset.normalize();
    }

    private static double orbitRadius(LivingEntity entity) {
        return Math.max(entity.getWidth() * 0.55, 0.45) + 0.38;
    }
}
