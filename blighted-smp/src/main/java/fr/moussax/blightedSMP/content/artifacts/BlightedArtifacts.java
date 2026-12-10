package fr.moussax.blightedSMP.content.artifacts;

import fr.moussax.blightedSMP.engine.items.BlightedItem;
import fr.moussax.blightedSMP.engine.items.ItemRarity;
import fr.moussax.blightedSMP.engine.items.ItemType;
import fr.moussax.blightedSMP.engine.loot.results.blightstone.ResonantBlightstoneItem;
import fr.moussax.blightedSMP.registry.RegistryModule;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;

import java.util.List;
import java.util.function.Consumer;

@SuppressWarnings("UnstableApiUsage")
public class BlightedArtifacts implements RegistryModule<Consumer<BlightedItem>> {

    @Override
    public void register(Consumer<BlightedItem> registry) {

        var twistedBanner = new BlightedItem(
                "TWISTED_BANNER",
                ItemType.UNCATEGORIZED,
                ItemRarity.SPECIAL,
                Material.BLACK_BANNER
        );
        twistedBanner.setDisplayName("Twisted Banner")
                .addLore(
                        "",
                        "§7 Once a §3war-standard§7 of the",
                        "§7 Forgotten, buried beneath the",
                        "§7 Keep until the cloth §3twisted§7",
                        "§7 alive with deep resonance."
                )
                .editItem(item -> item
                        .addBannerPatterns(List.of(
                                new Pattern(DyeColor.CYAN, PatternType.CURLY_BORDER),
                                new Pattern(DyeColor.BLACK, PatternType.BRICKS),
                                new Pattern(DyeColor.BLACK, PatternType.SMALL_STRIPES),
                                new Pattern(DyeColor.BLACK, PatternType.GUSTER),
                                new Pattern(DyeColor.CYAN, PatternType.CIRCLE),
                                new Pattern(DyeColor.BLACK, PatternType.FLOW)))
                        .editEquippable(equippable -> {
                            equippable.setSlot(EquipmentSlot.HEAD);
                            equippable.setEquipSound(Sound.ENTITY_WARDEN_LISTENING_ANGRY);
                        }))
                .addItemFlag(ItemFlag.HIDE_BANNER_PATTERNS)
                .preventPlacement()
                .fireResistant()
                .unstackable()
                .soulbound();

        var resonantBlightstone = new BlightedItem(
                "RESONANT_BLIGHTSTONE",
                ItemType.UNCATEGORIZED,
                ItemRarity.RARE,
                Material.PLAYER_HEAD
        );
        resonantBlightstone.setDisplayName("Resonant Blightstone")
                .addLore(
                        "",
                        "§7 Dredged from the Trenches, this",
                        "§7 stone still hums with a §3forgotten",
                        "§3 resonance §7strong enough to",
                        "§7 warp living flesh.", ""
                )
                .addLore("§8 Blight Sealed: §31❖")
                .editItem(item -> item
                        .setCustomSkullTexture("eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjU1YzhhYWM4OTkwZTQ1NmFiZjM1MDMwMTE1ZTM2YzdjNTY2NzgyZTEzZDgxYjFhNzcwOTk1ZmE1ZjM3YzgyMiJ9fX0=")
                        .preventEquipping())
                .unstackable()
                .preventPlacement()
                .addAbility(new ResonantBlightstoneItem.ResonantBlightstoneAbility());

        var echoingTwistedOrb = new BlightedItem(
                "ECHOING_TWISTED_ORB",
                ItemType.UNCATEGORIZED,
                ItemRarity.SPECIAL,
                Material.PLAYER_HEAD
        );
        echoingTwistedOrb.setDisplayName("Echoing Twisted Orb")
                .addLore(
                        "",
                        "§7 A fragment of something older",
                        "§7 than the hands that carried it.",
                        "§7 It echoes with the souls of",
                        "§7 the Blighted, yet never",
                        "§7 seems full."
                )
                .addLore("", "§8 Souls Bound: §30 ☠")
                .editItem(item -> item
                        .setCustomSkullTexture("eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTIwZTU5OWI1YjIzMDExNTdjYjE0ZWYwMGZmM2FmY2Y2ZjI3NWMzMjMwNjQwZDM0ZGI1NzU4MjI3MDQzY2Y0In19fQ==")
                        .preventEquipping())
                .fireResistant()
                .preventPlacement()
                .soulbound();

        var patternOfTheForgotten = new BlightedItem(
                "PATTERN_OF_THE_FORGOTTEN",
                ItemType.UNCATEGORIZED,
                ItemRarity.UNIQUE,
                Material.BORDURE_INDENTED_BANNER_PATTERN
        );
        patternOfTheForgotten.setDisplayName("Pattern of the Forgotten")
                .addLore(
                        "",
                        "§7 A brittle parchment inked in",
                        "§7 pale pigment, signed by no",
                        "§7 known hand.",
                        "",
                        " §7§o\"Wear what was woven. Feed",
                        "  §7§owhat echoes within. Wake the",
                        "  §7§odark with pale ink. At the old§r ",
                        "  §7§otable, let it remember.\"",
                        "  §8— Inscription of the",
                        "     §3☤ Forgotten",
                        ""
                )
                .soulbound();

        registry.accept(twistedBanner);
        registry.accept(echoingTwistedOrb);
        registry.accept(patternOfTheForgotten);
        registry.accept(resonantBlightstone);
    }
}
