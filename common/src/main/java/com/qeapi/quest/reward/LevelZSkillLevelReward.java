package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.LevelZCompat;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

// LevelZ skills are level-only (no per-skill XP pool), so this is the only LevelZ reward type;
// each skill already has a standalone icon by convention (LevelZCompat.skillIcon), so no override is needed.
public record LevelZSkillLevelReward(
        String skillId,
        int levels,
        Optional<ResourceLocation> textureOverrideId
) implements QuestReward {

    public LevelZSkillLevelReward(String skillId, int levels) {
        this(skillId, levels, Optional.empty());
    }

    public static final MapCodec<LevelZSkillLevelReward> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.STRING.fieldOf("skill_id").forGetter(LevelZSkillLevelReward::skillId),
                    Codec.INT.fieldOf("levels").forGetter(LevelZSkillLevelReward::levels),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(LevelZSkillLevelReward::textureOverrideId)
            ).apply(instance, LevelZSkillLevelReward::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return ResourceLocation.fromNamespaceAndPath("levelz", "levelz_skill_level");
    }

    @Override
    public void grant(ServerPlayer player) {
        if (!LevelZCompat.isLoaded()) {
            QuestAPI.LOGGER.warn("[LevelZSkillLevelReward] LevelZ isn't loaded - skipping reward for {}", skillId);
            return;
        }
        LevelZCompat.addSkillLevels(player, skillId, levels);
    }

    @Override
    public Component getDisplayText() {
        String displayName = LevelZCompat.isLoaded()
                ? LevelZCompat.getSkillDisplayName(skillId).map(Component::getString).orElse(skillId)
                : skillId;
        return Component.translatable("reward.quest_api.levelz_skill_level", levels, displayName);
    }

    @Override
    public Optional<ItemStack> getDisplayItem() {
        return Optional.empty();
    }
}
