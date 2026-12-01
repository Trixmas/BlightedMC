package fr.moussax.blightedSMP.commands.impl;

import fr.moussax.bedrock.commands.CommandArgument;
import fr.moussax.bedrock.ui.actionbar.Actionbar;
import fr.moussax.blightedSMP.commands.AdminCommand;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static fr.moussax.bedrock.text.Messenger.warn;

@CommandArgument(position = 0, suggestions = {"tank", "raw", "off"})
public final class CombatTestCommand extends AdminCommand {

    private static final List<PotionEffectType> MANAGED_EFFECTS = List.of(
            PotionEffectType.RESISTANCE,
            PotionEffectType.HEALTH_BOOST,
            PotionEffectType.REGENERATION,
            PotionEffectType.SATURATION
    );

    private enum CombatTestMode {
        TANK,
        RAW,
        OFF;

        static CombatTestMode parseOrNull(String rawModeName) {
            return switch (rawModeName.toLowerCase(Locale.ROOT)) {
                case "tank", "resist", "resistance", "mitigated" -> TANK;
                case "raw", "regen", "health" -> RAW;
                case "off", "clear", "none" -> OFF;
                default -> null;
            };
        }
    }

    @Override
    protected boolean executeAdmin(Player sender, Command command, String label, String[] arguments) {
        if (arguments.length > 1) {
            warn(sender, "Usage: /tank [tank|raw|off]");
            return false;
        }

        if (arguments.length == 0) {
            CombatTestMode toggledMode = hasAnyManagedEffect(sender) ? CombatTestMode.OFF : CombatTestMode.TANK;
            applyCombatTestMode(sender, toggledMode);
            return true;
        }

        CombatTestMode selectedMode = CombatTestMode.parseOrNull(arguments[0]);
        if (selectedMode == null) {
            warn(sender, "Unknown mode §4" + arguments[0] + "§c. Use: tank, raw, off.");
            return false;
        }

        applyCombatTestMode(sender, selectedMode);
        return true;
    }

    private void applyCombatTestMode(Player player, CombatTestMode combatTestMode) {
        clearManagedEffects(player);
        double baseMaxHealth = Objects.requireNonNull(player.getAttribute(Attribute.MAX_HEALTH)).getValue();

        switch (combatTestMode) {
            case TANK -> {
                applyInfiniteEffect(player, PotionEffectType.RESISTANCE, 3);
                applyInfiniteEffect(player, PotionEffectType.REGENERATION, 4);
                applyInfiniteEffect(player, PotionEffectType.SATURATION, 0);
                Actionbar.send(player, "§f§lCombat Test §fset to §aTANK");
            }
            case RAW -> {
                applyInfiniteEffect(player, PotionEffectType.HEALTH_BOOST, 9);
                applyInfiniteEffect(player, PotionEffectType.REGENERATION, 4);
                applyInfiniteEffect(player, PotionEffectType.SATURATION, 0);
                double boostedMaxHealth = Objects.requireNonNull(player.getAttribute(Attribute.MAX_HEALTH)).getValue();
                player.setHealth(boostedMaxHealth);
                Actionbar.send(player, "§f§lCombat Test §fset to §bRAW DAMAGE");
            }
            case OFF -> {
                player.setHealth(Math.min(player.getHealth(), baseMaxHealth));
                Actionbar.send(player, "§f§lCombat Test §ftoggled §cOFF");
            }
        }
    }

    private void applyInfiniteEffect(Player player, PotionEffectType effectType, int amplifier) {
        player.addPotionEffect(new PotionEffect(effectType, PotionEffect.INFINITE_DURATION, amplifier, false, false));
    }

    private void clearManagedEffects(Player player) {
        for (PotionEffectType effectType : MANAGED_EFFECTS) {
            player.removePotionEffect(effectType);
        }
    }

    private boolean hasAnyManagedEffect(Player player) {
        for (PotionEffectType effectType : MANAGED_EFFECTS) {
            if (player.hasPotionEffect(effectType)) {
                return true;
            }
        }
        return false;
    }
}
