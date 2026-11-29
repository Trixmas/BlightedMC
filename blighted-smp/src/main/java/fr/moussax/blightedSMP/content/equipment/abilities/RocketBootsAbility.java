package fr.moussax.blightedSMP.content.equipment.abilities;

import fr.moussax.blightedSMP.engine.items.abilities.AbstractFullSetBonus;
import fr.moussax.blightedSMP.engine.items.equipment.ArmorSetManager;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public sealed class RocketBootsAbility extends AbstractFullSetBonus implements
        Listener permits TwistedRocketBootsAbility {

    private final Set<UUID> usedDoubleJump = new HashSet<>();

    public RocketBootsAbility() {
        super(1);
    }

    @Override
    public String getName() {
        return "Propulsion Burst";
    }

    @Override
    public String[] getDescription() {
        return new String[]{
                "Double-jump mid-air to ignite a",
                "thrust that launches you forward. ",
                "§8Consumes durability on use."
        };
    }

    @Override
    public BonusCategory getCategory() {
        return BonusCategory.ABILITY;
    }

    @Override
    public void startAbilityEffect() {
        if (getAbilityOwner() == null) return;
        Player player = getAbilityOwner().getPlayer();
        if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            player.setAllowFlight(!((Entity) player).isOnGround());
        }
    }

    @Override
    public void stopAbilityEffect() {
        if (getAbilityOwner() == null) return;
        Player player = getAbilityOwner().getPlayer();
        resetMidAirState(player.getUniqueId());

        if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            player.setAllowFlight(false);
            player.setFlying(false);
        }
    }

    @EventHandler
    public void onPlayerToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();

        if (!isAbilityOwner(player)) return;
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return;

        event.setCancelled(true);
        player.setFlying(false);

        if (((Entity) player).isOnGround() || !canBoostMidAir(player)) {
            player.setAllowFlight(false);
            return;
        }

        onMidAirBoost(player);
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();

        if (!isAbilityOwner(player)) return;
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return;

        if (((Entity) player).isOnGround()) {
            resetMidAirState(player.getUniqueId());
            if (player.getAllowFlight()) {
                player.setAllowFlight(false);
            }
        } else if (canBoostMidAir(player) && !player.getAllowFlight()) {
            player.setAllowFlight(true);
        }
    }

    protected boolean canBoostMidAir(Player player) {
        return !usedDoubleJump.contains(player.getUniqueId());
    }

    protected void onMidAirBoost(Player player) {
        usedDoubleJump.add(player.getUniqueId());
        player.setAllowFlight(false);
        player.setVelocity(player.getLocation().getDirection().setY(0.6).multiply(1.4));

        applyDurabilityDamageToBoots(player, 1);

        player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 12, 0.2, 0.05, 0.2, 0.001);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 1.0f, 0.6f);
    }

    protected void resetMidAirState(UUID uuid) {
        usedDoubleJump.remove(uuid);
    }

    protected void applyDurabilityDamageToBoots(Player player, int damage) {
        ItemStack boots = player.getInventory().getBoots();
        if (boots == null || !boots.hasItemMeta()) return;

        ItemMeta meta = boots.getItemMeta();
        if (!(meta instanceof Damageable damageable)) return;

        int unbreakingLevel = boots.getEnchantmentLevel(Enchantment.UNBREAKING);

        int appliedDamage = 0;
        for (int i = 0; i < damage; i++) {
            if (unbreakingLevel > 0) {
                double skipChance = (double) unbreakingLevel / (unbreakingLevel + 1);
                if (ThreadLocalRandom.current().nextDouble() < skipChance) {
                    continue;
                }
            }
            appliedDamage++;
        }

        if (appliedDamage <= 0) return;

        int currentDamage = damageable.getDamage();
        var maxDurability = damageable.hasMaxDamage() ? damageable.getMaxDamage() : boots.getType().getMaxDurability();
        int durabilityDamage = currentDamage + appliedDamage;

        if (durabilityDamage >= maxDurability) {
            player.getInventory().setBoots(null);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);
            ArmorSetManager.updatePlayerArmor(getAbilityOwner());
        } else {
            damageable.setDamage(durabilityDamage);
            boots.setItemMeta(meta);
        }
    }
}
