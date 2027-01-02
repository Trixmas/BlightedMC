package fr.moussax.blightedSMP.content.entities;

import fr.moussax.blightedSMP.content.bosses.AstralRemnantKnight;
import fr.moussax.blightedSMP.content.bosses.GlacialSentinelKnight;
import fr.moussax.blightedSMP.content.bosses.InfernalWardenKnight;
import fr.moussax.blightedSMP.content.bosses.OathboundKnight;
import fr.moussax.blightedSMP.content.entities.powerful.Illusioner;
import fr.moussax.blightedSMP.content.factions.twisted.*;
import fr.moussax.blightedSMP.engine.entities.BlightedEntity;
import fr.moussax.blightedSMP.registry.RegistryModule;

import java.util.function.Consumer;

public class BlightedEntities implements RegistryModule<Consumer<BlightedEntity>> {

    @Override
    public void register(Consumer<BlightedEntity> registry) {
        registry.accept(new TwistedChicken());
        registry.accept(new TwistedCow());
        registry.accept(new TwistedPig());
        registry.accept(new TwistedSheep());
        registry.accept(new TwistedSkeleton());
        registry.accept(new TwistedSpider());
        registry.accept(new TwistedWolf());
        registry.accept(new TwistedZombie());
        registry.accept(new Illusioner());
        registry.accept(new CorruptionDummy());

        // Ancient Knights
        registry.accept(new AstralRemnantKnight());
        registry.accept(new GlacialSentinelKnight());
        registry.accept(new OathboundKnight());
        registry.accept(new InfernalWardenKnight());
    }
}
