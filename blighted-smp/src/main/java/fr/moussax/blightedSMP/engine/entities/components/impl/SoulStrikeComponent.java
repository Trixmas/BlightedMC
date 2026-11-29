package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public final class SoulStrikeComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_SOUL_STRIKE";
    private static final int RAMP_TICKS = 70;
    private static final int EXPIRE_TICKS = 100;
    private static final int MIN_TRIGGER_TICKS = 10;

    private static final Particle.DustTransition BRAND_DUST =
            new Particle.DustTransition(Color.fromRGB(160, 245, 255), Color.fromRGB(0, 195, 225), 0.90f);
    private static final Particle.DustOptions SPARK_CORE =
            new Particle.DustOptions(Color.fromRGB(240, 255, 255), 0.85f);

    private final double maxBonusMultiplier;
    private @Nullable UUID markedTargetId;
    private int markedTick;
    private int baselineRegenTicks;
    private boolean maxChargeNotified;

    public SoulStrikeComponent(int tier) {
        super(ID, tier);
        maxBonusMultiplier = 0.5 + 1.0 * this.tier;
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        clearMark();
    }

    @Override
    public void onTick(BlightedEntity owner) {
        if (markedTargetId == null) return;

        var entity = owner.getEntity();
        var world = entity.getWorld();
        if (!(Bukkit.getEntity(markedTargetId) instanceof LivingEntity target)
                || !target.isValid() || target.isDead() || !world.equals(target.getWorld())) {
            clearMark();
            return;
        }

        if (target instanceof Player player && !isCombatPlayer(player)) {
            clearMark();
            return;
        }

        var elapsed = entity.getTicksLived() - markedTick;
        if (elapsed >= EXPIRE_TICKS) {
            clearMark();
            return;
        }

        if (hasNewRegeneration(target)) {
            playCleanseEffects(target);
            clearMark();
            return;
        }

        renderBrandAura(target, elapsed);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
    }

    @Override
    public void onDealDamage(BlightedEntity owner, EntityDamageByEntityEvent event) {
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target)) return;
        if (!target.getUniqueId().equals(markedTargetId)) return;

        var entity = owner.getEntity();
        var elapsed = Math.max(0, entity.getTicksLived() - markedTick);
        clearMark();

        if (elapsed < MIN_TRIGGER_TICKS) return;

        if (target instanceof Player player && player.isBlocking()) {
            var center = target.getLocation().add(0, target.getHeight() * 0.55, 0);
            var world = target.getWorld();
            world.playSound(center, Sound.ITEM_SHIELD_BLOCK, 1.05f, 0.75f);
            world.playSound(center, Sound.BLOCK_SCULK_BREAK, 1.0f, 0.80f);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 8, 0.22, 0.22, 0.22, 0.04);
            return;
        }

        var intensity = currentIntensity(elapsed);
        var curve = Math.pow(intensity, 1.5);
        var multiplier = 1.0 + maxBonusMultiplier * curve;

        event.setDamage(event.getDamage() * multiplier);
        playDetonationEffects(target, elapsed, intensity);
    }

    @Override
    public void afterDealDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target) || !owner.isAlive()) return;
        if (event.getDamage() <= 0) return;
        if (target instanceof Player player && (!isCombatPlayer(player) || player.isBlocking())) return;

        markedTargetId = target.getUniqueId();
        markedTick = owner.getEntity().getTicksLived();
        baselineRegenTicks = currentRegenDuration(target);
        maxChargeNotified = false;

        var waist = target.getLocation().add(0, target.getHeight() * 0.25, 0);
        var radius = target.getWidth() * 0.5 + 0.34;
        var world = target.getWorld();

        world.playSound(waist, Sound.BLOCK_SCULK_CHARGE, 0.80f, 0.75f);
        world.playSound(waist, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.80f, 0.90f);

        for (var node = 0; node < 4; node++) {
            var angle = node * (Math.PI / 2.0);
            var point = waist.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 2, 0.04, 0.04, 0.04, 0, BRAND_DUST);
        }
    }

    private void renderBrandAura(LivingEntity target, int elapsed) {
        var world = target.getWorld();
        var charge = currentIntensity(elapsed);

        var height = target.getHeight() * (0.25 + 0.65 * charge);
        var radius = target.getWidth() * 0.5 + 0.34 - (0.10 * charge);
        var baseAngle = Math.toRadians(elapsed * (8.0 + 10.0 * charge));
        var center = target.getLocation().add(0, height, 0);

        for (var node = 0; node < 4; node++) {
            var angle = baseAngle + node * (Math.PI / 2.0);
            var point = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, BRAND_DUST);
        }

        var omenInterval = charge >= 1.0 ? 8 : 14;
        if (elapsed > 0 && elapsed % omenInterval == 0) {
            var omenOffset = radius + 0.06;
            var omenPos = center.clone().add(
                    Math.cos(baseAngle) * omenOffset,
                    0.12,
                    Math.sin(baseAngle) * omenOffset
            );
            world.spawnParticle(Particle.TRIAL_OMEN, omenPos, 1, 0.04, 0.06, 0.04, 0.01);
        }

        if (elapsed > 0 && elapsed % 15 == 0 && charge < 1.0) {
            var pulsePitch = 0.75f + 0.65f * (float) charge;
            world.playSound(center, Sound.BLOCK_SCULK_CHARGE, 0.50f, pulsePitch);
        }

        if (charge >= 1.0) {
            var crown = target.getLocation().add(0, target.getHeight() + 0.24, 0);
            world.spawnParticle(Particle.DUST, crown, 1, 0.08, 0.02, 0.08, 0, SPARK_CORE);
            if (!maxChargeNotified) {
                maxChargeNotified = true;
                world.playSound(crown, Sound.ENTITY_WARDEN_HEARTBEAT, 0.90f, 1.15f);
                world.playSound(crown, Sound.BLOCK_SCULK_CHARGE, 0.85f, 1.35f);
            }
        }
    }

    private void playDetonationEffects(LivingEntity target, int elapsed, double intensity) {
        var world = target.getWorld();
        var feet = target.getLocation().clone();
        var torso = feet.clone().add(0, target.getHeight() * 0.55, 0);
        var floatIntensity = (float) intensity;

        var impactVol = 0.65f + 0.75f * floatIntensity;
        var impactPitch = 0.90f - 0.30f * floatIntensity;
        var popVol = 0.60f + 0.50f * floatIntensity;
        var popPitch = 0.90f + 0.35f * floatIntensity;

        world.playSound(torso, Sound.ENTITY_WARDEN_ATTACK_IMPACT, impactVol, impactPitch);
        world.playSound(torso, Sound.BLOCK_SCULK_CATALYST_BLOOM, popVol, popPitch);
        if (intensity >= 0.35) {
            world.playSound(torso, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.25f + 0.35f * floatIntensity, 1.55f - 0.25f * floatIntensity);
        }

        var brandHeight = target.getHeight() * (0.25 + 0.65 * intensity);
        var brandRadius = target.getWidth() * 0.5 + 0.34 - (0.10 * intensity);
        var baseAngle = Math.toRadians(elapsed * (8.0 + 10.0 * intensity));
        var brandCenter = feet.clone().add(0, brandHeight, 0);

        for (var node = 0; node < 4; node++) {
            var angle = baseAngle + node * (Math.PI / 2.0);
            var nodePos = brandCenter.clone().add(Math.cos(angle) * brandRadius, 0, Math.sin(angle) * brandRadius);
            var inward = torso.toVector().subtract(nodePos.toVector());
            if (inward.lengthSquared() > 1e-6) {
                inward.normalize();
                world.spawnParticle(Particle.SCULK_SOUL, nodePos, 0, inward.getX(), inward.getY(), inward.getZ(), 0.20 + 0.10 * intensity);
            }
        }

        var popCount = 3 + (int) Math.round(5 * intensity);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, torso, popCount, 0.14, 0.18, 0.14, 0.04);

        if (intensity < 0.35) return;

        var speed = 0.14 + 0.12 * intensity;
        for (var i = 0; i < 4; i++) {
            var angle = baseAngle + i * (Math.PI / 2.0);
            var dx = Math.cos(angle);
            var dz = Math.sin(angle);
            world.spawnParticle(Particle.SCULK_SOUL, torso, 0, dx, 0.08 * intensity, dz, speed);
            if (intensity >= 0.65) {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, torso, 0, dx, 0.05, dz, speed * 0.8);
            }
        }
    }

    private void playCleanseEffects(LivingEntity target) {
        var center = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        var world = target.getWorld();
        world.playSound(center, Sound.PARTICLE_SOUL_ESCAPE, 0.90f, 1.15f);
        world.spawnParticle(Particle.SCULK_SOUL, center, 6, 0.25, 0.25, 0.25, 0.05);
    }

    private double currentIntensity(int elapsed) {
        return Math.clamp(elapsed / (double) RAMP_TICKS, 0.0, 1.0);
    }

    private boolean hasNewRegeneration(LivingEntity target) {
        var current = currentRegenDuration(target);
        var isRefreshed = current > baselineRegenTicks;
        baselineRegenTicks = Math.max(0, current);
        return isRefreshed;
    }

    private static int currentRegenDuration(LivingEntity target) {
        var effect = target.getPotionEffect(PotionEffectType.REGENERATION);
        return effect == null ? 0 : effect.getDuration();
    }

    private void clearMark() {
        markedTargetId = null;
        markedTick = 0;
        baselineRegenTicks = 0;
        maxChargeNotified = false;
    }
}
