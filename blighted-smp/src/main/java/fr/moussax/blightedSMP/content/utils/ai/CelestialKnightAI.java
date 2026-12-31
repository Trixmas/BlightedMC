package fr.moussax.blightedSMP.content.utils.ai;

import fr.moussax.blightedSMP.content.bosses.AstralRemnantKnight;
import fr.moussax.blightedSMP.engine.entities.EntityManager;
import fr.moussax.blightedSMP.engine.entities.defense.DamageType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.bukkit.craftbukkit.entity.CraftAbstractArrow;
import org.bukkit.craftbukkit.entity.CraftMob;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

public final class CelestialKnightAI implements Listener {

    private static final VarHandle TRIDENT_DEALT_DAMAGE;

    static {
        try {
            var lookup = MethodHandles.privateLookupIn(ThrownTrident.class, MethodHandles.lookup());
            TRIDENT_DEALT_DAMAGE = lookup.findVarHandle(ThrownTrident.class, "dealtDamage", boolean.class);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot resolve Spigot's trident impact state", exception);
        }
    }

    public static void init(LivingEntity spawned) {
        if (!(spawned instanceof CraftMob craftMob) || !(craftMob.getHandle() instanceof Enderman enderman)) return;

        enderman.goalSelector.removeAllGoals(goal -> true);
        enderman.targetSelector.removeAllGoals(goal -> true);

        enderman.goalSelector.addGoal(0, new FloatGoal(enderman));
        enderman.goalSelector.addGoal(2, new MeleeAttackGoal(enderman, 1.0D, true) {
            @Override
            protected void checkAndPerformAttack(net.minecraft.world.entity.LivingEntity target) {
                // Keep pursuit and facing here. Astral owns melee timing and shield handling.
            }
        });
        enderman.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(enderman, 1.0D));
        enderman.goalSelector.addGoal(8, new LookAtPlayerGoal(enderman, Player.class, 16.0F));

        enderman.targetSelector.addGoal(1, new HurtByTargetGoal(enderman));
        enderman.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                enderman,
                Player.class,
                0,
                false,
                false,
                null
        ));
    }

    private static boolean isAstralKnight(Entity entity) {
        return entity instanceof org.bukkit.entity.Enderman
                && EntityManager.getDirectBlightedEntity(entity.getUniqueId()) instanceof AstralRemnantKnight knight
                && knight.isAlive();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (isAstralKnight(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFireDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target) || !DamageType.FIRE.isImmune(target, event)
                || !isAstralKnight(target)) return;

        // Cancel before the shared damage listener plays a hurt animation and resets velocity.
        event.setCancelled(true);
        target.setFireTicks(0);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrowning(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.DROWNING && isAstralKnight(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(EntityTeleportEvent event) {
        if (isAstralKnight(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onArrowHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof CraftAbstractArrow arrow)
                || !(arrow.getShooter() instanceof LivingEntity shooter)) return;
        if (!(event.getHitEntity() instanceof CraftMob target)) return;
        if (!(EntityManager.getDirectBlightedEntity(target.getUniqueId()) instanceof AstralRemnantKnight knight)
                || !knight.isAlive() || target.isInsideVehicle()) return;

        var type = shooter instanceof org.bukkit.entity.Player
                ? org.bukkit.damage.DamageType.PLAYER_ATTACK : org.bukkit.damage.DamageType.MOB_ATTACK;
        var source = DamageSource.builder(type)
                .withDirectEntity(arrow)
                .withCausingEntity(shooter)
                .build();
        event.setCancelled(true);
        var handle = arrow.getHandle();
        if (handle instanceof ThrownTrident trident) {
            TRIDENT_DEALT_DAMAGE.set(trident, true);
            trident.setDeltaMovement(0, 0, 0);
        }
        target.damage(projectileDamage(arrow, target), source);
        if (!(handle instanceof ThrownTrident)) arrow.remove();
    }

    private static double projectileDamage(CraftAbstractArrow arrow, CraftMob target) {
        var handle = arrow.getHandle();
        var isTrident = handle instanceof ThrownTrident;
        var baseDamage = isTrident ? 8.0 : arrow.getDamage();
        var weapon = handle.getWeaponItem();
        if (weapon != null && handle.level() instanceof ServerLevel level) {
            var source = isTrident
                    ? handle.damageSources().trident(handle, handle.getOwner())
                    : handle.damageSources().arrow(handle, handle.getOwner());
            baseDamage = EnchantmentHelper.modifyDamage(level, weapon, target.getHandle(), source, (float) baseDamage);
        }
        if (isTrident) return baseDamage;
        var damage = (int) Math.ceil(Math.clamp(arrow.getVelocity().length() * baseDamage, 0.0, Integer.MAX_VALUE));
        if (!arrow.isCritical()) return damage;
        return Math.min(Integer.MAX_VALUE, (long) damage + handle.getRandom().nextInt(damage / 2 + 2));
    }
}
