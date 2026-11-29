package fr.moussax.blightedSMP.content.equipment.abilities;

import fr.moussax.bedrock.text.Messenger;
import fr.moussax.blightedSMP.engine.items.abilities.AbilityTrigger;
import fr.moussax.blightedSMP.engine.items.abilities.ItemAbility;
import fr.moussax.blightedSMP.engine.player.BlightedPlayer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class RiftStepAbility implements ItemAbility<PlayerInteractEvent> {

    private static final int MAX_DISTANCE = 16;
    private static final int MANA_COST = 5;

    @Override
    public String getName() {
        return "Riftstep";
    }

    @Override
    public AbilityTrigger getTrigger() {
        return AbilityTrigger.RIGHT_CLICK;
    }

    @Override
    public String[] getDescription() {
        return new String[]{
                "Blink through the void toward your ",
                "gaze, up to §e" + MAX_DISTANCE + " §7blocks away."
        };
    }

    @Override
    public int getManaCost() {
        return MANA_COST;
    }

    @Override
    public boolean triggerAbility(PlayerInteractEvent event) {
        BlightedPlayer blightedPlayer = BlightedPlayer.get(event.getPlayer());
        Player player = blightedPlayer.getPlayer();
        Location targetLocation = getTargetedEyeLocation(player);

        if (targetLocation == null) {
            Messenger.warn(player, "Obstructed destination!");
            return false;
        }

        Location departureLocation = player.getLocation();
        targetLocation.setYaw(departureLocation.getYaw());
        targetLocation.setPitch(departureLocation.getPitch());

        World world = player.getWorld();
        spawnSculkRiftEffects(world, departureLocation, false);

        if (!player.teleport(targetLocation)) {
            return false;
        }

        if (player.getGameMode() == GameMode.SURVIVAL) {
            var usedItem = player.getInventory().getItemInMainHand();
            usedItem.setAmount(usedItem.getAmount() - 1);
            player.getInventory().setItemInMainHand(usedItem);
        }

        spawnSculkRiftEffects(world, targetLocation, true);

        return true;
    }

    private void spawnSculkRiftEffects(World world, Location feetLocation, boolean isArrival) {
        Location centerLocation = feetLocation.clone().add(0.0, 1.0, 0.0);

        if (isArrival) {
            world.playSound(centerLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.5f);
            world.playSound(centerLocation, Sound.BLOCK_SCULK_CHARGE, 0.8f, 1.25f);
            world.playSound(centerLocation, Sound.PARTICLE_SOUL_ESCAPE, 0.9f, 0.85f);

            world.spawnParticle(Particle.WITCH, centerLocation, 8, 0.12, 0.65, 0.12, 0.02);
            world.spawnParticle(Particle.PORTAL, centerLocation, 10, 0.15, 0.7, 0.15, 0.08);

            int ringPointCount = 12;
            double ringRadius = 0.75;
            Location ringCenter = feetLocation.clone().add(0.0, 0.85, 0.0);
            for (int index = 0; index < ringPointCount; index++) {
                double angle = (2.0 * Math.PI * index) / ringPointCount;
                double offsetX = Math.cos(angle) * ringRadius;
                double offsetZ = Math.sin(angle) * ringRadius;
                Location ringPoint = ringCenter.clone().add(offsetX, 0.0, offsetZ);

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

    private Location getTargetedEyeLocation(Player player) {
        Location eyeLocation = player.getEyeLocation();
        Vector lookDirection = eyeLocation.getDirection();

        RayTraceResult traceResult = player.getWorld().rayTraceBlocks(
                eyeLocation,
                lookDirection,
                MAX_DISTANCE,
                FluidCollisionMode.NEVER,
                true
        );

        if (traceResult != null && traceResult.getHitBlock() != null) {
            Block hitBlock = traceResult.getHitBlock();
            BlockFace hitFace = traceResult.getHitBlockFace();

            if (hitFace != null) {
                Block adjacentBlock = hitBlock.getRelative(hitFace);
                Location adjacentLocation = adjacentBlock.getLocation().add(0.5, 0.0, 0.5);
                if (isSafeLocation(adjacentLocation, false)) {
                    return adjacentLocation;
                }
            }

            Location topOfBlock = hitBlock.getLocation().add(0.5, 1.0, 0.5);
            if (isSafeLocation(topOfBlock, false)) {
                return topOfBlock;
            }

            return null;
        }

        Vector maxOffset = lookDirection.clone().normalize().multiply(MAX_DISTANCE);
        Location airDestination = eyeLocation.clone().add(maxOffset);
        if (isSafeLocation(airDestination, false)) {
            return airDestination;
        }

        return null;
    }

    private boolean isSafeLocation(Location location, boolean requireGround) {
        Block feetBlock = location.getBlock();
        Block headBlock = feetBlock.getRelative(BlockFace.UP);
        Block groundBlock = feetBlock.getRelative(BlockFace.DOWN);

        if (feetBlock.getType().isSolid() || headBlock.getType().isSolid()) {
            return false;
        }

        return !requireGround || groundBlock.getType().isSolid();
    }
}
