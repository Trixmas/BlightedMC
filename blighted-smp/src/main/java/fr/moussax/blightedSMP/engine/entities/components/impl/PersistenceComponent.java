package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Objects;

public final class PersistenceComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_PERSISTENCE";
    private static final String HEALTH = "corruption_persistence_health";
    private static final String RESISTANCE = "corruption_persistence_resistance";

    private static final int STAGGER_TICKS = 60;
    private static final int CUE_INTERVAL_TICKS = 10;
    private static final BlockData ANCHOR_BLOCK = Material.DEEPSLATE.createBlockData();
    private static final Particle.DustTransition ANCHOR_DUST =
            new Particle.DustTransition(Color.fromRGB(210, 255, 255), Color.fromRGB(0, 220, 220), 1.15f);

    private int staggerEndsTick;
    private int nextCue;

    public PersistenceComponent(int tier) {
        super(ID, tier);
    }

    @Override
    public void onInit(LivingEntity entity) {
        var maximum = entity.getAttribute(Attribute.MAX_HEALTH);
        var health = entity.getHealth();
        var previousMaximum = Objects.requireNonNull(maximum).getValue();
        applyModifier(entity, Attribute.MAX_HEALTH, HEALTH, 0.20 * tier, Operation.MULTIPLY_SCALAR_1);
        if (health >= previousMaximum) entity.setHealth(maximum.getValue());

        // Knockback resistance is capped at 1 even when other modifiers are present.
        applyModifier(entity, Attribute.KNOCKBACK_RESISTANCE, RESISTANCE, 1.0, Operation.ADD_NUMBER);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        staggerEndsTick = 0;
        nextCue = 0;
        removeModifier(entity, Attribute.MAX_HEALTH, HEALTH);
        removeModifier(entity, Attribute.KNOCKBACK_RESISTANCE, RESISTANCE);
        var maximum = Objects.requireNonNull(entity.getAttribute(Attribute.MAX_HEALTH)).getValue();
        if (!entity.isDead() && entity.getHealth() > maximum) entity.setHealth(maximum);
    }

    @Override
    public void onTick(BlightedEntity owner) {
        var entity = owner.getEntity();
        var now = entity.getTicksLived();
        if (staggerEndsTick != 0 && now >= staggerEndsTick) {
            staggerEndsTick = 0;
            applyModifier(entity, Attribute.KNOCKBACK_RESISTANCE, RESISTANCE, 1.0, Operation.ADD_NUMBER);
            showAnchorRestored(entity);
        }
        if (now < nextCue) return;

        nextCue = now + CUE_INTERVAL_TICKS;
        if (staggerEndsTick == 0) {
            showFortifiedAnchor(entity, now);
        } else {
            showStaggeredState(entity, now);
        }
    }

    private void showFortifiedAnchor(LivingEntity entity, int now) {
        var world = entity.getWorld();
        var shoulders = entity.getLocation().add(0, entity.getHeight() * 0.78, 0);
        world.spawnParticle(Particle.TRIAL_OMEN, shoulders, 2, 0.28, 0.18, 0.28, 0.01);

        var feet = entity.getLocation().add(0, 0.08, 0);
        var radius = entity.getWidth() * 0.5 + 0.35;
        var baseAngle = Math.toRadians(now * 3.0);

        for (var node = 0; node < 4; node++) {
            var angle = baseAngle + node * (Math.PI / 2.0);
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var point = feet.clone().add(radius * horizontal, 0, radius * depth);

            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, ANCHOR_DUST);
            if (node % 2 == 0) {
                world.spawnParticle(Particle.SCULK_SOUL, point.clone().add(0, 0.25, 0), 0, 0, -0.06, 0, 1.0);
            }
        }
    }

    private void showStaggeredState(LivingEntity entity, int now) {
        var head = entity.getLocation().add(0, entity.getHeight() + 0.15, 0);
        var world = entity.getWorld();
        var radius = entity.getWidth() * 0.45 + 0.15;
        var angle = Math.toRadians(now * 16.0);

        for (var i = 0; i < 2; i++) {
            var current = angle + i * Math.PI;
            var point = head.clone().add(Math.cos(current) * radius, 0, Math.sin(current) * radius);
            world.spawnParticle(Particle.SCULK_SOUL, point, 0, 0, 0.03, 0, 1.0);
            world.spawnParticle(Particle.GLOW_SQUID_INK, point, 1, 0.04, 0.04, 0.04, 0.01);
        }
    }

    private void showAnchorRestored(LivingEntity entity) {
        var feet = entity.getLocation().add(0, 0.12, 0);
        var world = entity.getWorld();
        var radius = entity.getWidth() * 0.5 + 0.35;

        for (var node = 0; node < 8; node++) {
            var angle = node * Math.TAU / 8;
            var point = feet.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, point, 1, 0.04, 0.04, 0.04, 0.01);
        }
        world.playSound(feet, Sound.BLOCK_SCULK_CHARGE, 0.90f, 0.60f);
        world.playSound(feet, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.85f, 0.65f);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        if (event.getFinalDamage() <= 0) return;

        var entity = owner.getEntity();
        var world = entity.getWorld();
        var center = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
        var isExplosion = switch (event.getCause()) {
            case ENTITY_EXPLOSION, BLOCK_EXPLOSION -> true;
            default -> false;
        };

        if (!isExplosion && !(event.getDamageSource().getDirectEntity() instanceof WindCharge)) {
            if (staggerEndsTick != 0) return;

            world.spawnParticle(Particle.BLOCK, center, 6, 0.25, 0.25, 0.25, 0.05, ANCHOR_BLOCK);
            world.spawnParticle(Particle.GLOW_SQUID_INK, center, 3, 0.18, 0.18, 0.18, 0.02);
            world.playSound(center, Sound.BLOCK_DEEPSLATE_HIT, 0.90f, 0.60f);
            world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.75f, 0.65f);
            return;
        }

        event.setDamage(2.5 * event.getDamage());
        staggerEndsTick = entity.getTicksLived() + STAGGER_TICKS;
        removeModifier(entity, Attribute.KNOCKBACK_RESISTANCE, RESISTANCE);

        world.playSound(center, Sound.ENTITY_IRON_GOLEM_DAMAGE, 0.95f, 0.60f);
        world.playSound(center, Sound.BLOCK_SCULK_SHRIEKER_BREAK, 0.85f, 0.85f);
        world.playSound(center, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 0.90f, 0.65f);

        var feet = entity.getLocation().add(0, 0.15, 0);
        var radius = entity.getWidth() * 0.5 + 0.35;
        for (var point = 0; point < 8; point++) {
            var angle = point * Math.TAU / 8;
            var horizontal = Math.cos(angle);
            var depth = Math.sin(angle);
            var origin = feet.clone().add(radius * horizontal, 0, radius * depth);
            world.spawnParticle(Particle.SCULK_SOUL, origin, 0, horizontal, 0.06, depth, 0.15);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, origin, 1, 0, 0, 0, 0, ANCHOR_DUST);
        }
        world.spawnParticle(Particle.CRIT, center, 6, 0.3, 0.3, 0.3, 0.1);
    }
}
