package fr.moussax.blightedSMP.content.equipment.abilities;

import fr.moussax.bedrock.text.Messenger;
import fr.moussax.blightedSMP.engine.items.abilities.AbilityTrigger;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class RiftStepAbility implements ItemAbility<PlayerInteractEvent> {

    private static final int MAX_DISTANCE = 16;
    private static final int MANA_COST = 5;

    @Override
    public @NonNull String getName() {
        return "Riftstep";
    }

    @Override
    public @NonNull AbilityTrigger getTrigger() {
        return AbilityTrigger.RIGHT_CLICK;
    }

    @Override
    public String[] getDescription() {
        return new String[]{
                "Blink through the void toward",
                "your gaze, up to §e" + MAX_DISTANCE + " §7blocks away."
        };
    }

    @Override
    public int getManaCost() {
        return MANA_COST;
    }

    @Override
    public boolean triggerAbility(@NonNull BlightedPlayer blightedPlayer, @NonNull PlayerInteractEvent event) {
        var player = blightedPlayer.getPlayer();
        var targetLocation = findDestination(player);

        if (targetLocation == null) {
            Messenger.warn(player, "Obstructed destination!");
            return false;
        }

        var departureLocation = player.getLocation();
        targetLocation.setYaw(departureLocation.getYaw());
        targetLocation.setPitch(departureLocation.getPitch());

        var world = player.getWorld();
        spawnSculkRiftEffects(world, departureLocation, false);

        if (!player.teleport(targetLocation)) {
            return false;
        }

        if (player.getGameMode() == GameMode.SURVIVAL) {
            var heldItem = player.getInventory().getItemInMainHand();
            heldItem.setAmount(heldItem.getAmount() - 1);
            player.getInventory().setItemInMainHand(heldItem);
        }

        spawnSculkRiftEffects(world, targetLocation, true);
        return true;
    }

    private void spawnSculkRiftEffects(World world, Location feetLocation, boolean isArrival) {
        var centerLocation = feetLocation.clone().add(0.0, 1.0, 0.0);

        if (isArrival) {
            world.playSound(centerLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.5f);
            world.playSound(centerLocation, Sound.BLOCK_SCULK_CHARGE, 0.8f, 1.25f);
            world.playSound(centerLocation, Sound.PARTICLE_SOUL_ESCAPE, 0.9f, 0.85f);

            world.spawnParticle(Particle.WITCH, centerLocation, 8, 0.12, 0.65, 0.12, 0.02);
            world.spawnParticle(Particle.PORTAL, centerLocation, 10, 0.15, 0.7, 0.15, 0.08);

            var ringPointCount = 12;
            var ringRadius = 0.75;
            var ringCenter = feetLocation.clone().add(0.0, 0.85, 0.0);
            for (var index = 0; index < ringPointCount; index++) {
                var angle = (2.0 * Math.PI * index) / ringPointCount;
                var ringPoint = ringCenter.clone().add(Math.cos(angle) * ringRadius, 0.0, Math.sin(angle) * ringRadius);

                world.spawnParticle(Particle.WITCH, ringPoint, 1, 0.02, 0.05, 0.02, 0.01);
                if (index % 2 == 0) {
                    world.spawnParticle(Particle.SCULK_CHARGE_POP, ringPoint, 1, 0.0, 0.02, 0.0, 0.0);
                }
            }

            world.spawnParticle(Particle.SCULK_SOUL, feetLocation.clone().add(0.0, 0.2, 0.0), 5, 0.3, 0.15, 0.3, 0.04);
            return;
        }

        world.spawnParticle(Particle.WITCH, centerLocation, 14, 0.15, 0.65, 0.15, 0.02);
        world.spawnParticle(Particle.PORTAL, centerLocation, 8, 0.45, 0.6, 0.45, -0.35);
        world.spawnParticle(Particle.SCULK_SOUL, feetLocation.clone().add(0.0, 0.3, 0.0), 3, 0.2, 0.2, 0.2, 0.03);
    }

    private @Nullable Location findDestination(Player player) {
        var eyeLocation = player.getEyeLocation();
        var lookDirection = eyeLocation.getDirection();

        var traceResult = player.getWorld().rayTraceBlocks(
                eyeLocation,
                lookDirection,
                MAX_DISTANCE,
                FluidCollisionMode.NEVER,
                true
        );

        if (traceResult != null && traceResult.getHitBlock() != null) {
            var hitBlock = traceResult.getHitBlock();
            var hitFace = traceResult.getHitBlockFace();

            if (hitFace != null) {
                var adjacentLocation = hitBlock.getRelative(hitFace).getLocation().add(0.5, 0.0, 0.5);
                if (hasPlayerClearance(adjacentLocation)) {
                    return adjacentLocation;
                }
            }

            var topOfBlock = hitBlock.getLocation().add(0.5, 1.0, 0.5);
            return hasPlayerClearance(topOfBlock) ? topOfBlock : null;
        }

        var airDestination = eyeLocation.clone().add(lookDirection.normalize().multiply(MAX_DISTANCE));
        return hasPlayerClearance(airDestination) ? airDestination : null;
    }

    private boolean hasPlayerClearance(Location location) {
        var feetBlock = location.getBlock();
        var headBlock = feetBlock.getRelative(BlockFace.UP);
        return !feetBlock.getType().isSolid() && !headBlock.getType().isSolid();
    }
}
