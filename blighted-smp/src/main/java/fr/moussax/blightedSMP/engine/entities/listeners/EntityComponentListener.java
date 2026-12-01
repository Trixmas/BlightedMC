package fr.moussax.blightedSMP.engine.entities.listeners;

import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.components.impl.BurningComponent;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import static fr.moussax.blightedSMP.engine.entities.EntityManager.getBlightedEntity;

public final class EntityComponentListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        var attacker = attackingEntity(event);
        if (attacker == null) return;

        for (var component : attacker.getComponents()) {
            component.onDealDamage(attacker, event);
            if (event.isCancelled()) return;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterEntityDamage(EntityDamageEvent event) {
        var attacker = attackingEntity(event);
        if (attacker == null) return;

        for (var component : attacker.getComponents()) {
            component.afterDealDamage(attacker, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getHitEntity() instanceof LivingEntity target)) return;

        var defender = getBlightedEntity(target);
        if (defender == null) return;

        if (!(event.getEntity() instanceof Snowball snowball)
                || defender.getComponent(BurningComponent.class) == null) return;

        // Vanilla snowballs deal no damage to most mobs.
        event.setCancelled(true);
        var source = DamageSource.builder(DamageType.THROWN).withDirectEntity(snowball);
        if (snowball.getShooter() instanceof LivingEntity shooter) source.withCausingEntity(shooter);
        target.damage(1.0, source.build());
        snowball.remove();
    }

    private BlightedEntity attackingEntity(EntityDamageEvent event) {
        var source = event.getDamageSource().getCausingEntity();
        if (source == null && event instanceof EntityDamageByEntityEvent attack) {
            source = attack.getDamager();
            if (source instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
                source = shooter;
            }
        }
        return getBlightedEntity(source);
    }
}
