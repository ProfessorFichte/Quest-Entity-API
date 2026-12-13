package com.qeapi.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

// Overwrites the world marker texture for one or more of the 5 states in QuestMarkerRenderer.MarkerState.
public record MarkerTextureOverrides(
        Optional<ResourceLocation> available,
        Optional<ResourceLocation> active,
        Optional<ResourceLocation> ready,
        Optional<ResourceLocation> done,
        Optional<ResourceLocation> enraged
) {
    public static final Codec<MarkerTextureOverrides> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ResourceLocation.CODEC.optionalFieldOf("available").forGetter(MarkerTextureOverrides::available),
                    ResourceLocation.CODEC.optionalFieldOf("active").forGetter(MarkerTextureOverrides::active),
                    ResourceLocation.CODEC.optionalFieldOf("ready").forGetter(MarkerTextureOverrides::ready),
                    ResourceLocation.CODEC.optionalFieldOf("done").forGetter(MarkerTextureOverrides::done),
                    ResourceLocation.CODEC.optionalFieldOf("enraged").forGetter(MarkerTextureOverrides::enraged)
            ).apply(instance, MarkerTextureOverrides::new)
    );
}
