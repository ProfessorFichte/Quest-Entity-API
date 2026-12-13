package com.qeapi.client.gui;

import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class RewardTexts {

    private RewardTexts() {}

    static Component text(QuestReward reward) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return reward.getDisplayText();
        if (SpellEngineClientCompat.isLoaded()) {
            if (reward instanceof SpellBindReward spellBind) {
                return SpellEngineClientCompat.spellBindText(spellBind, mc.player);
            }
            if (reward instanceof SpellScrollReward scroll && scroll.picksFromBook() && SpellEngineClientCompat.hasBookSpell(scroll)) {
                return Component.translatable("reward.quest_api.spell_scroll_from_book", scroll.amount());
            }
        }
        return reward.getDisplayText(mc.level.registryAccess());
    }
}
