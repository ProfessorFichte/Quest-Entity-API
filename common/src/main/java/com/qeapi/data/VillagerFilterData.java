package com.qeapi.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.level.biome.Biome;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public record VillagerFilterData(
        List<ResourceLocation> professionIds,
        List<ResourceLocation> biomeIds,
        List<TagKey<Biome>> biomeTags,
        Optional<Integer> tradingLevel
) {

    public static final VillagerFilterData EMPTY = new VillagerFilterData(List.of(), List.of(), List.of(), Optional.empty());

    public static final Codec<VillagerFilterData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("profession_ids", List.of()).forGetter(VillagerFilterData::professionIds),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("biome_ids", List.of()).forGetter(VillagerFilterData::biomeIds),
                    FlexibleListCodec.listOrSingle(TagKey.codec(Registries.BIOME)).optionalFieldOf("biome_tags", List.of()).forGetter(VillagerFilterData::biomeTags),
                    Codec.INT.optionalFieldOf("trading_level").forGetter(VillagerFilterData::tradingLevel)
            ).apply(instance, VillagerFilterData::new)
    );

    public boolean isEmpty() {
        return professionIds.isEmpty() && biomeIds.isEmpty() && biomeTags.isEmpty() && tradingLevel.isEmpty();
    }

    public boolean matches(Entity candidate) {
        if (isEmpty()) return true;
        if (!(candidate instanceof Villager villager)) return false;

        if (!professionIds.isEmpty()) {
            ResourceLocation professionId = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession());
            if (professionId == null || professionIds.stream().noneMatch(id -> matchesProfession(id, professionId))) {
                return false;
            }
        }

        if (tradingLevel.isPresent() && villager.getVillagerData().getLevel() < tradingLevel.get()) {
            return false;
        }

        if (!biomeIds.isEmpty() || !biomeTags.isEmpty()) {
            Holder<Biome> biome = candidate.level().getBiome(candidate.blockPosition());
            boolean biomeMatches = biomeIds.stream().anyMatch(biome::is) || biomeTags.stream().anyMatch(biome::is);
            if (!biomeMatches) return false;
        }

        return true;
    }

    public void applyTo(Villager villager, RandomSource random) {
        VillagerData data = villager.getVillagerData();
        if (!professionIds.isEmpty()) {
            ResourceLocation picked = professionIds.get(random.nextInt(professionIds.size()));
            data = data.setProfession(BuiltInRegistries.VILLAGER_PROFESSION.get(picked));
        }
        int level = Math.max(data.getLevel(), tradingLevel.orElse(1));
        villager.setVillagerData(data.setLevel(level));
        // without any trade xp a villager drops its job again when it has no workstation
        villager.setVillagerXp(Math.max(1, VillagerData.getMinXpPerLevel(level)));
    }

    // a bare "mason" in JSON parses to minecraft:mason, so a namespaced registry key still matches it
    private static boolean matchesProfession(ResourceLocation filterId, ResourceLocation professionId) {
        return filterId.equals(professionId)
                || (professionId.getNamespace().equals("minecraft") && filterId.getPath().equals(professionId.getPath()));
    }

    public static VillagerFilterData professions(String... professionIds) {
        return new VillagerFilterData(
                Arrays.stream(professionIds).map(ResourceLocation::parse).toList(),
                List.of(), List.of(), Optional.empty());
    }

    public VillagerFilterData withBiomes(String... biomeIds) {
        return new VillagerFilterData(professionIds,
                Arrays.stream(biomeIds).map(ResourceLocation::parse).toList(),
                biomeTags, tradingLevel);
    }

    public VillagerFilterData withTradingLevel(int level) {
        return new VillagerFilterData(professionIds, biomeIds, biomeTags, Optional.of(level));
    }
}
