package com.qeapi.compat;

import com.qeapi.QuestAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.puffish.skillsmod.api.Category;
import net.puffish.skillsmod.api.Experience;
import net.puffish.skillsmod.api.SkillsAPI;

// Only reference these classes after isLoaded(), so the JVM never resolves them without the mod.
public final class PufferfishSkillsCompat {

    private static final String MOD_ID = "puffish_skills";

    private PufferfishSkillsCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    public static void addExperience(ServerPlayer player, ResourceLocation skillTreeId, int amount) {
        SkillsAPI.getCategory(skillTreeId).flatMap(Category::getExperience).ifPresentOrElse(
                experience -> experience.addTotal(player, amount),
                () -> QuestAPI.LOGGER.warn("[PufferfishSkillsCompat] Unknown skill tree: {}", skillTreeId)
        );
    }

    // skillsmod has no "add level" call, so the extra XP to reach (current level + levels) is computed.
    public static void addLevels(ServerPlayer player, ResourceLocation skillTreeId, int levels) {
        SkillsAPI.getCategory(skillTreeId).flatMap(Category::getExperience).ifPresentOrElse(
                experience -> {
                    int currentLevel = experience.getLevel(player);
                    int currentTotal = experience.getTotal(player);
                    int targetTotal = experience.getRequiredTotal(currentLevel + levels);
                    if (targetTotal > currentTotal) {
                        experience.addTotal(player, targetTotal - currentTotal);
                    }
                },
                () -> QuestAPI.LOGGER.warn("[PufferfishSkillsCompat] Unknown skill tree: {}", skillTreeId)
        );
    }
}
