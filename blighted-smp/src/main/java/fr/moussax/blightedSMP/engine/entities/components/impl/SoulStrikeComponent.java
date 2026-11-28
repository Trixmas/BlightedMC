package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public final class SoulStrikeComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_SOUL_STRIKE";
    private static final int CHARGE_WINDOW_TICKS = 80;
    private static final int EXPIRE_TICKS = 140;
    private static final double BONUS_PER_SECOND = 0.25;
    private static final double MAX_HEALTH_EXECUTE_RATIO = 0.04;

    private static final Color SOUL_CYAN = Color.fromRGB(0, 220, 220);
    private static final Particle.DustTransition BRAND_DUST =
            new Particle.DustTransition(Color.fromRGB(160, 245, 255), Color.fromRGB(0, 195, 225), 1.0f);
    private static final Particle.DustTransition DETONATE_PLASMA =
            new Particle.DustTransition(Color.fromRGB(230, 255, 255), SOUL_CYAN, 1.65f);
    private static final Particle.DustOptions SLASH_CORE =
            new Particle.DustOptions(Color.fromRGB(240, 255, 255), 1.15f);

    private @Nullable UUID markedTargetId;
    private int markedTick;
    private int baselineRegenTicks;
    private boolean maxChargeNotified;
    private boolean detonatedThisHit;

    public SoulStrikeComponent(int tier) {
        super(ID, tier);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        clearMark();
        detonatedThisHit = false;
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
    public void onDealDamage(BlightedEntity owner, EntityDamageByEntityEvent event) {
        detonatedThisHit = false;
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target)) return;
        if (!target.getUniqueId().equals(markedTargetId)) return;

        var entity = owner.getEntity();
        var elapsed = Math.max(0, entity.getTicksLived() - markedTick);
        clearMark();
        detonatedThisHit = true;

        if (elapsed < 10) return;

        if (target instanceof Player player && player.isBlocking()) {
            var center = target.getLocation().add(0, target.getHeight() * 0.55, 0);
            var world = target.getWorld();
            world.playSound(center, Sound.ITEM_SHIELD_BLOCK, 1.05f, 0.75f);
            world.playSound(center, Sound.BLOCK_SCULK_BREAK, 1.0f, 0.80f);
            world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 8, 0.22, 0.22, 0.22, 0.04);
            return;
        }

        var seconds = Math.min(CHARGE_WINDOW_TICKS, elapsed) / 20.0;
        var intensity = seconds / (CHARGE_WINDOW_TICKS / 20.0);
        var multiplier = 1.0 + (BONUS_PER_SECOND * tier * seconds);

        var maxHealthAttr = target.getAttribute(Attribute.MAX_HEALTH);
        var maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;
        var executeBonus = maxHealth * MAX_HEALTH_EXECUTE_RATIO * tier * intensity;

        event.setDamage(event.getDamage() * multiplier + executeBonus);
        playDetonationEffects(entity, target, intensity);
    }

    @Override
    public void afterDealDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (detonatedThisHit) {
            detonatedThisHit = false;
            return;
        }
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target) || !owner.isAlive()) return;
        if (event.getDamage() <= 0) return;
        if (target instanceof Player player && (!isCombatPlayer(player) || player.isBlocking())) return;

        markedTargetId = target.getUniqueId();
        markedTick = owner.getEntity().getTicksLived();
        baselineRegenTicks = currentRegenDuration(target);
        maxChargeNotified = false;

        var center = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        var world = target.getWorld();
        world.playSound(center, Sound.BLOCK_SCULK_CHARGE, 0.85f, 0.70f);
        world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.85f, 0.85f);
        world.spawnParticle(Particle.SCULK_SOUL, center, 4, 0.18, 0.18, 0.18, 0.04);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        if (markedTargetId == null || event.getFinalDamage() <= 0) return;
        var attacker = event.getDamageSource().getCausingEntity();
        if (attacker == null || !markedTargetId.equals(attacker.getUniqueId())) return;

        // Striking the mob while branded vents the stored soul charge back onto the mob (1.4x punish)
        event.setDamage(1.4 * event.getDamage());
        clearMark();

        var entity = owner.getEntity();
        var center = entity.getLocation().add(0, entity.getHeight() * 0.55, 0);
        var world = entity.getWorld();
        world.playSound(center, Sound.BLOCK_SCULK_BREAK, 1.0f, 0.80f);
        world.playSound(center, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.95f, 1.15f);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 8, 0.24, 0.24, 0.24, 0.04);
    }

    private void renderBrandAura(LivingEntity target, int elapsed) {
        var world = target.getWorld();
        var charge = Math.clamp(elapsed / (double) CHARGE_WINDOW_TICKS, 0.0, 1.0);
        var height = target.getHeight() * (0.25 + 0.65 * charge);
        var radius = target.getWidth() * 0.5 + 0.35 - (0.12 * charge);
        var baseAngle = Math.toRadians(elapsed * (8.0 + 10.0 * charge));
        var center = target.getLocation().add(0, height, 0);

        for (var node = 0; node < 4; node++) {
            var angle = baseAngle + node * (Math.PI / 2.0);
            var point = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, BRAND_DUST);
        }

        if (charge >= 1.0) {
            var crown = target.getLocation().add(0, target.getHeight() + 0.22, 0);
            world.spawnParticle(Particle.TRIAL_OMEN, crown, 1, 0.12, 0.08, 0.12, 0.01);
            if (!maxChargeNotified) {
                maxChargeNotified = true;
                world.playSound(crown, Sound.ENTITY_WARDEN_HEARTBEAT, 0.95f, 1.15f);
                world.playSound(crown, Sound.BLOCK_SCULK_CHARGE, 0.95f, 1.10f);
            }
        }
    }

    private void playDetonationEffects(LivingEntity attacker, LivingEntity target, double intensity) {
        var world = target.getWorld();
        var feet = target.getLocation().clone();
        var center = feet.clone().add(0, target.getHeight() * 0.55, 0);
        var floatIntensity = (float) intensity;

        var slamVolume = 1.45f + 0.35f * floatIntensity;
        var boomVolume = 0.65f + 0.30f * floatIntensity;
        var crunchVolume = 0.85f + 0.30f * floatIntensity;

        world.playSound(center, Sound.ENTITY_WARDEN_ATTACK_IMPACT, slamVolume, 0.50f);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, boomVolume, 0.50f);
        world.playSound(center, Sound.ENTITY_IRON_GOLEM_DAMAGE, crunchVolume, 0.50f);
        world.playSound(center, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.25f, 0.55f);

        if (target instanceof Player victim) {
            var ears = victim.getLocation();
            victim.playSound(ears, Sound.ENTITY_WARDEN_ATTACK_IMPACT, slamVolume, 0.50f);
            victim.playSound(ears, Sound.ENTITY_GENERIC_EXPLODE, boomVolume, 0.50f);
        }

        world.spawnParticle(Particle.FLASH, center, 1, 0, 0, 0, 0, SOUL_CYAN);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 14, 0.28, 0.35, 0.28, 0.05);

        var pillarHeight = target.getHeight() + 0.85;
        for (var step = 0; step < 10; step++) {
            var y = (step / 9.0) * pillarHeight;
            var point = feet.clone().add(0, y, 0);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 2, 0.12, 0.04, 0.12, 0, DETONATE_PLASMA);
            if (step % 2 == 0) {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, point, 2, 0.14, 0.05, 0.14, 0.03);
            }
        }

        var forward = center.toVector().subtract(attacker.getLocation().toVector()).setY(0);
        if (forward.lengthSquared() == 0) {
            forward = attacker.getLocation().getDirection().setY(0);
        }
        forward.normalize();
        var right = new org.bukkit.util.Vector(-forward.getZ(), 0, forward.getX());
        var slashSpan = 0.85 + 0.35 * intensity;

        for (var i = -5; i <= 5; i++) {
            var t = i / 5.0;
            var slashA = center.clone()
                    .add(right.clone().multiply(t * slashSpan))
                    .add(0, t * slashSpan * 0.75, 0);
            var slashB = center.clone()
                    .add(right.clone().multiply(t * slashSpan))
                    .add(0, -t * slashSpan * 0.75, 0);

            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, slashA, 1, 0, 0, 0, 0, DETONATE_PLASMA);
            world.spawnParticle(Particle.DUST, slashA, 1, 0, 0, 0, 0, SLASH_CORE);
            if (intensity >= 0.5) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, slashB, 1, 0, 0, 0, 0, DETONATE_PLASMA);
            }
        }

        Bukkit.getScheduler().runTaskLater(BlightedSMP.getInstance(), () -> {
            if (!world.equals(center.getWorld())) return;
            var wavePoints = 16;
            var startRadius = 0.45;
            for (var point = 0; point < wavePoints; point++) {
                var angle = point * Math.TAU / wavePoints;
                var horizontal = Math.cos(angle);
                var depth = Math.sin(angle);
                var origin = center.clone().add(startRadius * horizontal, -0.15, startRadius * depth);
                world.spawnParticle(Particle.SCULK_SOUL, origin, 0, horizontal, 0.04, depth, 0.26 + 0.10 * intensity);
                if (point % 2 == 0) {
                    world.spawnParticle(Particle.SOUL_FIRE_FLAME, origin, 0, horizontal, 0.05, depth, 0.18);
                }
            }
        }, 2L);
    }

    private void playCleanseEffects(LivingEntity target) {
        var center = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        var world = target.getWorld();
        world.playSound(center, Sound.PARTICLE_SOUL_ESCAPE, 0.90f, 1.15f);
        world.spawnParticle(Particle.SCULK_SOUL, center, 6, 0.25, 0.25, 0.25, 0.05);
    }

    private boolean hasNewRegeneration(LivingEntity target) {
        var current = currentRegenDuration(target);
        if (current <= 0) {
            baselineRegenTicks = 0;
            return false;
        }
        return current > baselineRegenTicks;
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
