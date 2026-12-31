package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class FreezingComponent extends SoulCorruptionComponent {

    public static final String ID = "CORRUPTION_FREEZING";

    public FreezingComponent(int tier) {
        super(ID, tier);
    }

    @Override
    public void afterDealDamage(BlightedEntity owner, EntityDamageEvent event) {
        if (!isWeaponHit(event) || !(event.getEntity() instanceof LivingEntity target)) return;
        if (event.getDamage() <= 0 || (target instanceof Player player && player.isBlocking())) return;

        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, tier - 1));
        target.addPotionEffect(new PotionEffect(PotionEffectType.FREEZING, 60 * tier, tier - 1));
        target.setFreezeTicks(Math.max(target.getFreezeTicks(), 80 * tier));
        var center = target.getLocation().add(0, target.getHeight() / 2.0, 0);
        var world = target.getWorld();
        world.spawnParticle(Particle.SNOWFLAKE, center, 6, 0.25, 0.25, 0.25, 0.01);
        world.playSound(center, Sound.BLOCK_GLASS_BREAK, 0.45f, 1.7f);
    }

    @Override
    public void onDamageTaken(BlightedEntity owner, EntityDamageEvent event) {
        var isFire = switch (event.getCause()) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> true;
            default -> false;
        };
        var type = event.getDamageSource().getDamageType();
        var weapon = attackingWeapon(event);
        var hasFireEnchantment = weapon != null && (weapon.containsEnchantment(Enchantment.FIRE_ASPECT)
                || weapon.containsEnchantment(Enchantment.FLAME));
        var isFireball = event.getDamageSource().getDirectEntity() instanceof Fireball
                || type == DamageType.FIREBALL || type == DamageType.UNATTRIBUTED_FIREBALL;
        if (!isFire && !hasFireEnchantment && !isFireball) return;

        event.setDamage(2.0 * event.getDamage());
        if (event.getFinalDamage() <= 0) return;

        var entity = owner.getEntity();
        entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.6f, 1.2f);
    }
}
