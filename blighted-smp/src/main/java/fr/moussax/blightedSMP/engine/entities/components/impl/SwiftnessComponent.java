package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

public final class SwiftnessComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_SWIFTNESS";
    private static final String MOVEMENT = "corruption_swiftness_movement";
    private static final int MAX_RUSH_STACKS = 3;
    private static final int RUSH_TICKS = 70;
    private static final int OVERDRIVE_SOUND_INTERVAL = 15;
    private static final Particle.DustTransition SLIPSTREAM_DUST =
            new Particle.DustTransition(Color.fromRGB(210, 255, 255), Color.fromRGB(0, 220, 220), 0.90f);

    private int rushStacks;
    private int rushExpiresTick;
    private int nextOverdriveSound;

    public SwiftnessComponent(int tier) {
        super(ID, tier);
    }

    @Override
    public void onInit(LivingEntity entity) {
        clearRush(entity, false);
    }

    @Override
    public void onDestroy(LivingEntity entity) {
        clearRush(entity, false);
    }

    @Override
    public void onTick(BlightedEntity owner) {
        if (rushStacks == 0) return;

        var entity = owner.getEntity();
        var now = entity.getTicksLived();
        if (now >= rushExpiresTick || isSlowed(entity)) {
            clearRush(entity, true);
            return;
        }

        var location = entity.getLocation();
        var world = entity.getWorld();
        var backward = location.getDirection().setY(0);
        if (backward.lengthSquared() > 0) {
            backward.normalize().multiply(-0.35);
        }

        var feet = location.clone().add(0, 0.12, 0);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, feet, rushStacks, 0.22, 0.04, 0.22, 0.015);
        if (backward.lengthSquared() > 0) {
            world.spawnParticle(Particle.SCULK_SOUL, feet, 0, backward.getX(), 0.04, backward.getZ(), 0.25);
        }

        if (rushStacks < MAX_RUSH_STACKS) return;

        var shoulders = location.clone().add(0, entity.getHeight() * 0.78, 0);
        world.spawnParticle(Particle.TRIAL_OMEN, shoulders, 1, 0.22, 0.14, 0.22, 0.01);

        for (var point = 0; point < 3; point++) {
            var heightRatio = 0.2 + point * 0.3;
            var streak = location.clone()
                    .add(backward)
                    .add(0, entity.getHeight() * heightRatio, 0);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, streak, 1, 0.04, 0.04, 0.04, 0, SLIPSTREAM_DUST);
            if (point == 1) {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, streak, 1, 0.05, 0.05, 0.05, 0.01);
            }
        }

        if (now >= nextOverdriveSound) {
            nextOverdriveSound = now + OVERDRIVE_SOUND_INTERVAL;
            world.playSound(location, Sound.BLOCK_SCULK_SPREAD, 0.85f, 1.25f);
            world.playSound(location, Sound.PARTICLE_SOUL_ESCAPE, 0.95f, 1.15f);
        }
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        var entity = owner.getEntity();
        var source = event.getDamageSource();
        if (isSlowed(entity) || source.getDirectEntity() instanceof WindCharge) {
            clearRush(entity, rushStacks > 0);
            event.setDamage(1.75 * event.getDamage());
            if (event.getFinalDamage() > 0) {
                var center = entity.getLocation().add(0, entity.getHeight() / 2.0, 0);
                var world = entity.getWorld();
                world.playSound(center, Sound.BLOCK_SCULK_BREAK, 0.95f, 0.85f);
                world.spawnParticle(Particle.SCULK_CHARGE_POP, center, 6, 0.22, 0.22, 0.22, 0.03);
            }
            return;
        }
        if (event.getFinalDamage() <= 0) return;
        if (!(source.getCausingEntity() instanceof LivingEntity attacker) || attacker.equals(entity)) return;

        var now = entity.getTicksLived();
        if (rushStacks > 0 && now >= rushExpiresTick) clearRush(entity, false);
        rushExpiresTick = now + RUSH_TICKS;
        if (rushStacks == MAX_RUSH_STACKS) return;

        rushStacks++;
        applyModifier(entity, Attribute.MOVEMENT_SPEED, MOVEMENT, 0.15 * tier * rushStacks, Operation.MULTIPLY_SCALAR_1);

        var location = entity.getLocation();
        var world = entity.getWorld();
        var step = rushStacks - 1;
        world.playSound(location, Sound.ENTITY_VEX_CHARGE, 0.70f, 0.85f + step * 0.18f);
        world.playSound(location, Sound.BLOCK_SCULK_CHARGE, 0.95f, 0.80f + step * 0.20f);

        if (rushStacks == MAX_RUSH_STACKS) {
            nextOverdriveSound = now + OVERDRIVE_SOUND_INTERVAL;
            var shoulders = location.clone().add(0, entity.getHeight() * 0.78, 0);
            world.spawnParticle(Particle.TRIAL_OMEN, shoulders, 3, 0.25, 0.15, 0.25, 0.02);
            world.playSound(location, Sound.PARTICLE_SOUL_ESCAPE, 1.0f, 1.05f);
        }
    }

    private void clearRush(LivingEntity entity, boolean playStallSound) {
        if (playStallSound && entity != null && entity.isValid()) {
            var location = entity.getLocation();
            var world = entity.getWorld();
            var center = location.clone().add(0, entity.getHeight() / 2.0, 0);
            world.playSound(location, Sound.ENTITY_VEX_HURT, 0.80f, 0.70f);
            world.playSound(location, Sound.BLOCK_SCULK_BREAK, 0.95f, 0.80f);
            world.spawnParticle(Particle.GLOW_SQUID_INK, center, 6, 0.22, 0.22, 0.22, 0.03);
        }
        rushStacks = 0;
        rushExpiresTick = 0;
        nextOverdriveSound = 0;
        if (entity != null) {
            removeModifier(entity, Attribute.MOVEMENT_SPEED, MOVEMENT);
        }
    }

    private boolean isSlowed(LivingEntity entity) {
        if (entity.hasPotionEffect(PotionEffectType.SLOWNESS)) return true;

        var location = entity.getLocation();
        return isSlowingBlock(location.getBlock().getType())
                || isSlowingBlock(location.add(0, entity.getHeight() / 2.0, 0).getBlock().getType());
    }

    private boolean isSlowingBlock(Material material) {
        return material == Material.COBWEB || material == Material.POWDER_SNOW;
    }
}
