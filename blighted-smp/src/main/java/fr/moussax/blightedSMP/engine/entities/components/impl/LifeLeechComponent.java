package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public final class LifeLeechComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_LIFE_LEECH";
    private static final Particle.DustTransition LEECH_TRANSITION =
            new Particle.DustTransition(Color.fromRGB(220, 35, 65), Color.fromRGB(0, 220, 220), 1.0f);

    private @Nullable UUID pendingTargetId;
    private double pendingAbsorption;

    public LifeLeechComponent(int tier) {
        super(ID, tier);
    }

    @Override
    public void onDealDamage(BlightedEntity owner, EntityDamageByEntityEvent event) {
        if (isWeaponHit(event) && event.getEntity() instanceof LivingEntity target) {
            pendingTargetId = target.getUniqueId();
            pendingAbsorption = target.getAbsorptionAmount();
        } else {
            pendingTargetId = null;
            pendingAbsorption = 0.0;
        }
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        pendingTargetId = null;
        pendingAbsorption = 0.0;
    }

    @Override
    public void afterDealDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target) || !owner.isAlive()) {
            pendingTargetId = null;
            return;
        }

        var absorbed = target.getUniqueId().equals(pendingTargetId)
                ? Math.max(0.0, pendingAbsorption - target.getAbsorptionAmount())
                : 0.0;
        pendingTargetId = null;

        var entity = owner.getEntity();
        var center = entity.getLocation().add(0, entity.getHeight() * 0.55, 0);
        var world = entity.getWorld();
        var actualRedHealthDamage = Math.max(0.0, event.getFinalDamage());

        if (actualRedHealthDamage == 0) {
            if (absorbed > 0) {
                world.playSound(center, Sound.BLOCK_SCULK_HIT, 0.70f, 0.65f);
                world.spawnParticle(Particle.GLOW_SQUID_INK, center, 3, 0.14, 0.14, 0.14, 0.02);
            }
            return;
        }

        var maximum = Objects.requireNonNull(entity.getAttribute(Attribute.MAX_HEALTH)).getValue();
        var health = entity.getHealth();
        var healed = Math.min(maximum, health + actualRedHealthDamage * 0.15 * tier);
        var restoredHealth = healed > health;
        if (restoredHealth) {
            entity.setHealth(healed);
        }

        if (target.getWorld().equals(world)) {
            var start = target.getLocation().add(0, target.getHeight() * 0.55, 0);
            var siphon = center.toVector().subtract(start.toVector());
            var length = siphon.length();

            for (var point = 0; point <= 7; point++) {
                var progress = point / 7.0;
                var location = start.clone().add(siphon.clone().multiply(progress));
                location.add(0, Math.sin(progress * Math.PI) * 0.32, 0);
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, location, 1, 0, 0, 0, 0, LEECH_TRANSITION);
            }

            if (length > 0.05) {
                var pull = siphon.multiply(1.0 / length);
                for (var wisp = 0; wisp < 3; wisp++) {
                    var offset = start.clone().add(
                            (wisp - 1) * 0.12,
                            0.08 + wisp * 0.06,
                            (1 - wisp) * 0.12
                    );
                    world.spawnParticle(Particle.SCULK_SOUL, offset, 0,
                            pull.getX(), pull.getY() + 0.08, pull.getZ(), 0.22);
                }
            }
        }

        if (restoredHealth) {
            world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 6, 0.18, 0.22, 0.18, 0.03);
            world.playSound(center, Sound.ENTITY_ALLAY_ITEM_TAKEN, 0.70f, 0.60f);
            world.playSound(center, Sound.BLOCK_SCULK_SPREAD, 0.95f, 0.75f);
            world.playSound(center, Sound.PARTICLE_SOUL_ESCAPE, 0.85f, 0.80f);
        } else {
            world.playSound(center, Sound.PARTICLE_SOUL_ESCAPE, 0.70f, 0.90f);
        }
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        var entity = owner.getEntity();
        var weapon = attackingWeapon(event);
        var weakened = entity.hasPotionEffect(PotionEffectType.POISON) || entity.hasPotionEffect(PotionEffectType.WITHER)
                || event.getCause() == EntityDamageEvent.DamageCause.POISON
                || event.getCause() == EntityDamageEvent.DamageCause.WITHER;
        if (!weakened && (weapon == null || !weapon.containsEnchantment(Enchantment.SMITE))) return;

        event.setDamage(1.5 * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        var torso = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
        var world = entity.getWorld();
        world.playSound(torso, Sound.BLOCK_SCULK_BREAK, 0.90f, 0.80f);
        world.spawnParticle(Particle.GLOW_SQUID_INK, torso, 5, 0.20, 0.22, 0.20, 0.03);
    }
}
