package com.qeapi.compat;

import com.qeapi.QuestAPI;
import net.levelz.access.LevelManagerAccess;
import net.levelz.level.LevelManager;
import net.levelz.level.Skill;
import net.levelz.util.LevelHelper;
import net.levelz.util.PacketHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

// Only reference these classes after isLoaded(), so the JVM never resolves them without the mod.
// LevelZ only ships a Fabric build.
public final class LevelZCompat {

    private static final String MOD_ID = "levelz";

    private LevelZCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    public static ResourceLocation skillIcon(String skillId) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, "textures/gui/sprites/" + skillId + ".png");
    }

    private static Optional<Skill> findSkill(String skillKey) {
        return LevelManager.SKILLS.values().stream()
                .filter(skill -> skill.getKey().equals(skillKey))
                .findFirst();
    }

    public static Optional<Component> getSkillDisplayName(String skillKey) {
        return findSkill(skillKey).map(Skill::getText);
    }

    public static int getSkillLevel(Player player, String skillKey) {
        Optional<Skill> skill = findSkill(skillKey);
        if (skill.isEmpty()) return 0;
        LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
        return levelManager.getSkillLevel(skill.get().getId());
    }

    // setSkillLevel() has no side effects, so client sync and attribute reapplication are replicated from LevelZ's own handlers.
    public static void addSkillLevels(ServerPlayer player, String skillKey, int levels) {
        Optional<Skill> skillOpt = findSkill(skillKey);
        if (skillOpt.isEmpty()) {
            QuestAPI.LOGGER.warn("[LevelZCompat] Unknown skill: {}", skillKey);
            return;
        }

        Skill skill = skillOpt.get();
        LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
        int newLevel = Math.min(levelManager.getSkillLevel(skill.getId()) + levels, skill.getMaxLevel());
        levelManager.setSkillLevel(skill.getId(), newLevel);

        LevelHelper.updateSkill(player, skill);
        PacketHelper.updatePlayerSkills(player, null);
    }
}
