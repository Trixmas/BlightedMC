package fr.moussax.blightedSMP.engine.loot.results.blightstone;

import fr.moussax.blightedSMP.BlightedSMP;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.MainHand;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

public final class BlightstoneConsumptionEffect {

    private static final int STRIKE_TICK = 3;
    private static final int ABSORB_END_TICK = 12;
    private static final int TOTAL_TICKS = 16;

    private static final Particle.DustOptions OMINOUS_CYAN_DUST =
            new Particle.DustOptions(Color.fromRGB(0, 145, 175), 0.72f);
    private static final Particle.DustTransition ABYSSAL_RESHAPE_TRANSITION =
            new Particle.DustTransition(Color.fromRGB(65, 210, 220), Color.fromRGB(0, 110, 140), 0.95f);

    private static final BlockData DARK_PRISMARINE_DATA = Material.DARK_PRISMARINE.createBlockData();
    private static final BlockData SCULK_DATA = Material.SCULK.createBlockData();

    private BlightstoneConsumptionEffect() {
    }

    /** Plays the consumption effect from the dominant hand of an online player on the server thread. */
    public static void play(@Nullable Player player) {
        if (player == null || !player.isOnline()) return;

        var plugin = BlightedSMP.getInstance();
        if (plugin == null) return;

        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    cancel();
                    return;
                }

                var world = player.getWorld();
                var stonePoint = getStoneOrigin(player);
                var chestTarget = player.getLocation().add(0, 1.15, 0);

                // Beat 1 (Ticks 0 - 2): Two opposing abyssal cyan points pinch onto the stone
                if (tick < STRIKE_TICK) {
                    var pinch = 0.26 * (1.0 - (tick / (double) STRIKE_TICK));
                    var yawRadians = Math.toRadians(player.getLocation().getYaw());
                    var yawCosine = Math.cos(yawRadians);
                    var yawSine = Math.sin(yawRadians);

                    var leftPinch = stonePoint.clone().add(-yawCosine * pinch, 0.04 * pinch, -yawSine * pinch);
                    var rightPinch = stonePoint.clone().add(yawCosine * pinch, -0.04 * pinch, yawSine * pinch);

                    world.spawnParticle(Particle.DUST, leftPinch, 1, 0, 0, 0, 0, OMINOUS_CYAN_DUST);
                    world.spawnParticle(Particle.DUST, rightPinch, 1, 0, 0, 0, 0, OMINOUS_CYAN_DUST);
                }

                // Beat 2 (Tick 3): Heavy single-strike fracture & directional shard spray
                else if (tick == STRIKE_TICK) {
                    var forward = player.getLocation().getDirection().normalize();
                    var shardOrigin = stonePoint.clone().add(forward.clone().multiply(0.18));

                    world.spawnParticle(
                            Particle.BLOCK,
                            shardOrigin,
                            7,
                            forward.getX() * 0.15 + 0.04,
                            0.06,
                            forward.getZ() * 0.15 + 0.04,
                            0.09,
                            DARK_PRISMARINE_DATA
                    );
                    world.spawnParticle(Particle.BLOCK, shardOrigin, 5, 0.05, 0.05, 0.05, 0.07, SCULK_DATA);
                    world.spawnParticle(Particle.SCULK_CHARGE_POP, stonePoint, 4, 0.04, 0.04, 0.04, 0.03);
                }

                // Beat 3 (Ticks 4 - 11): Twin opposing helical Blight filaments draw into the chest
                else if (tick < ABSORB_END_TICK) {
                    var progress = (tick - STRIKE_TICK) / (double) (ABSORB_END_TICK - STRIKE_TICK);
                    var eased = progress * progress;
                    var helixRadius = 0.26 * Math.sin(progress * Math.PI);
                    var twist = progress * Math.PI * 1.5;

                    var axis = chestTarget.toVector().subtract(stonePoint.toVector());
                    if (axis.lengthSquared() < 1e-5) {
                        axis = new Vector(0, 0, 1);
                    } else {
                        axis.normalize();
                    }
                    var referenceUp = Math.abs(axis.getY()) > 0.9 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
                    var rightBasis = axis.getCrossProduct(referenceUp).normalize();
                    var upBasis = rightBasis.getCrossProduct(axis).normalize();

                    var spine = stonePoint.clone().add(
                            (chestTarget.getX() - stonePoint.getX()) * eased,
                            (chestTarget.getY() - stonePoint.getY()) * eased,
                            (chestTarget.getZ() - stonePoint.getZ()) * eased
                    );

                    for (var strand = 0; strand < 2; strand++) {
                        var angle = twist + (strand * Math.PI);
                        var cosine = Math.cos(angle) * helixRadius;
                        var sine = Math.sin(angle) * helixRadius;

                        var filamentPosition = spine.clone().add(
                                rightBasis.getX() * cosine + upBasis.getX() * sine,
                                rightBasis.getY() * cosine + upBasis.getY() * sine,
                                rightBasis.getZ() * cosine + upBasis.getZ() * sine
                        );

                        var soulParticle = (strand == 0) ? Particle.SCULK_SOUL : Particle.SOUL;
                        world.spawnParticle(soulParticle, filamentPosition, 1, 0, 0, 0, 0);

                        if (tick % 2 == 0) {
                            world.spawnParticle(Particle.DUST, filamentPosition, 1, 0, 0, 0, 0, OMINOUS_CYAN_DUST);
                        }
                    }
                }

                // Beat 4 (Ticks 12 - 15): Ominous Blight assimilation wave around the chest
                else if (tick < TOTAL_TICKS) {
                    var step = tick - ABSORB_END_TICK;
                    var radius = 0.28 + (step * 0.09);

                    if (step == 0) {
                        world.spawnParticle(Particle.SCULK_CHARGE_POP, chestTarget, 4, 0.1, 0.12, 0.1, 0.02);
                        world.spawnParticle(Particle.SCULK_SOUL, chestTarget, 2, 0.14, 0.1, 0.14, 0.02);
                    }

                    var points = 8;
                    for (var point = 0; point < points; point++) {
                        var theta = (point * Math.PI * 2.0) / points + (step * 0.25);
                        var ringPoint = chestTarget.clone().add(
                                Math.cos(theta) * radius,
                                0,
                                Math.sin(theta) * radius
                        );
                        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ringPoint, 1, 0, 0, 0, 0, ABYSSAL_RESHAPE_TRANSITION);
                    }
                }

                if (tick >= TOTAL_TICKS - 1) {
                    cancel();
                    return;
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static Location getStoneOrigin(Player player) {
        var eye = player.getEyeLocation();
        var flatForward = eye.getDirection().setY(0);
        if (flatForward.lengthSquared() < 1e-4) {
            flatForward = new Vector(0, 0, 1);
        } else {
            flatForward.normalize();
        }
        var side = new Vector(-flatForward.getZ(), 0, flatForward.getX());
        var lateralOffset = player.getMainHand() == MainHand.LEFT ? -0.24 : 0.24;
        return eye.clone()
                .subtract(0, 0.28, 0)
                .add(flatForward.multiply(0.62))
                .add(side.multiply(lateralOffset));
    }
}
