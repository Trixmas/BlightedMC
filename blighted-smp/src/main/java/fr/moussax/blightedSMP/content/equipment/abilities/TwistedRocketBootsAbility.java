package fr.moussax.blightedSMP.content.equipment.abilities;

import org.bukkit.*;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class TwistedRocketBootsAbility extends RocketBootsAbility {

    private static final long CHAIN_COOLDOWN_MS = 350L;

    private static final Particle.DustTransition BLIGHT_THRUST_DUST = new Particle.DustTransition(
            Color.fromRGB(0x2CF5F5),
            Color.fromRGB(0x0B5E6E),
            1.15f
    );
    private static final Particle.DustOptions RING_DUST = new Particle.DustOptions(
            Color.fromRGB(0x18D6D6),
            0.85f
    );

    private final Map<UUID, Integer> chainCount = new HashMap<>();
    private final Map<UUID, Long> lastBoostTime = new HashMap<>();

    @Override
    public String getName() {
        return "Twisted Propulsion";
    }

    @Override
    public String[] getDescription() {
        return new String[]{
                "Double-jump repeatedly mid-air to chain ",
                "corrupted bursts of §3Blight§7 thrust. ",
                "§8Consumes durability on use."
        };
    }

    @Override
    protected boolean canBoostMidAir(Player player) {
        return true;
    }

    @Override
    protected void onMidAirBoost(Player player) {
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();

        player.setAllowFlight(true);

        if (now - lastBoostTime.getOrDefault(uuid, 0L) < CHAIN_COOLDOWN_MS) {
            return;
        }

        int currentChain = chainCount.getOrDefault(uuid, 0);
        chainCount.put(uuid, currentChain + 1);
        lastBoostTime.put(uuid, now);

        player.setVelocity(player.getLocation().getDirection().setY(0.6).multiply(1.4));
        applyDurabilityDamageToBoots(player, currentChain >= 1 ? 2 : 1);
        spawnTwistedThrustEffects(player);
    }

    private void spawnTwistedThrustEffects(Player player) {
        Location feet = player.getLocation().add(0, 0.1, 0);
        World world = player.getWorld();

        // Core cyan-to-teal Blight exhaust cloud
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, feet, 16, 0.22, 0.08, 0.22, 0.02, BLIGHT_THRUST_DUST);

        // Tight radial propulsion ring at boot level
        int ringPoints = 12;
        double radius = 0.55;
        for (int i = 0; i < ringPoints; i++) {
            double angle = (2 * Math.PI * i) / ringPoints;
            double offsetX = Math.cos(angle) * radius;
            double offsetZ = Math.sin(angle) * radius;
            world.spawnParticle(Particle.DUST, feet.getX() + offsetX, feet.getY(), feet.getZ() + offsetZ, 1, 0, 0, 0, 0, RING_DUST);
        }

        world.spawnParticle(Particle.SCULK_CHARGE_POP, feet, 6, 0.2, 0.05, 0.2, 0.03);
        world.playSound(feet, Sound.ENTITY_BAT_TAKEOFF, 1.0f, 0.55f);
        world.playSound(feet, Sound.BLOCK_SCULK_CHARGE, 0.8f, 1.2f);
    }

    @Override
    protected void resetMidAirState(UUID uuid) {
        chainCount.remove(uuid);
        lastBoostTime.remove(uuid);
    }
}
