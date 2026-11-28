package fr.moussax.blightedSMP.engine.entities.components.impl;

import fr.moussax.blightedSMP.BlightedSMP;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.engine.entities.components.EntityComponent;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Shared tier and combat source rules for Soul Corruption affixes.
 */
sealed abstract class SoulCorruptionComponent implements EntityComponent permits
        BubbleShieldComponent, BurningComponent, ChainsComponent, DeflectComponent,
        FreezingComponent, GravityPulseComponent, LifeLeechComponent, PersistenceComponent,
        SoulStrikeComponent, SoulWaveComponent, SwiftnessComponent, ZappingComponent {

    protected final int tier;
    private final String id;

    SoulCorruptionComponent(String id, int tier) {
        this.id = id;
        this.tier = Math.clamp(tier, 1, 3);
    }

    @Override
    public final String getId() {
        return id;
    }

    @Override
    public final int getTier() {
        return tier;
    }

    @Override
    public abstract void onDamageTaken(BlightedEntity owner, EntityDamageEvent event);

    @Override
    public final void onDamageTaken(BlightedEntity owner, EntityDamageByEntityEvent event) {
        onDamageTaken(owner, (EntityDamageEvent) event);
    }

    protected static boolean isMelee(EntityDamageEvent event) {
        return switch (event.getCause()) {
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK -> true;
            default -> false;
        };
    }

    protected static boolean isWeaponHit(EntityDamageEvent event) {
        return isMelee(event) || event.getCause() == EntityDamageEvent.DamageCause.PROJECTILE;
    }

    protected static @Nullable ItemStack attackingWeapon(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent attack)) return null;
        if (attack.getDamager() instanceof Trident trident) return trident.getItem();
        if (attack.getDamager() instanceof AbstractArrow arrow) return arrow.getWeapon();
        if (isMelee(event) && attack.getDamager() instanceof LivingEntity attacker) {
            var equipment = attacker.getEquipment();
            return equipment == null ? null : equipment.getItemInMainHand();
        }
        return null;
    }

    protected static @Nullable Player nearbyTarget(LivingEntity entity, double radius) {
        if (entity instanceof Mob mob && mob.getTarget() instanceof Player player
                && isCombatPlayer(player) && player.getWorld() == entity.getWorld()
                && entity.getLocation().distanceSquared(player.getLocation()) <= radius * radius) {
            return player;
        }
        return null;
    }

    protected static boolean isCombatPlayer(Entity candidate) {
        return candidate instanceof Player player && player.isValid() && !player.isDead()
                && player.getGameMode() != GameMode.SPECTATOR && player.getGameMode() != GameMode.CREATIVE;
    }

    protected static void applyModifier(LivingEntity entity, Attribute attribute, String key,
                                        double amount, AttributeModifier.Operation operation) {
        var instance = entity.getAttribute(attribute);
        if (instance == null) return;

        removeModifier(entity, attribute, key);
        var namespacedKey = new NamespacedKey(BlightedSMP.getInstance(), key);
        instance.addModifier(new AttributeModifier(namespacedKey, amount, operation, EquipmentSlotGroup.ANY));
    }

    protected static void removeModifier(LivingEntity entity, Attribute attribute, String key) {
        var instance = entity.getAttribute(attribute);
        if (instance == null) return;

        var namespacedKey = new NamespacedKey(BlightedSMP.getInstance(), key);
        for (var modifier : instance.getModifiers()) {
            if (modifier.getKey().equals(namespacedKey)) instance.removeModifier(modifier);
        }
    }
}
