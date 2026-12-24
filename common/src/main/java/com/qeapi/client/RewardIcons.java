package com.qeapi.client;

import com.qeapi.QuestAPI;
import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.compat.LevelZCompat;
import com.qeapi.compat.ModCompatUtil;
import com.qeapi.quest.reward.EnchantRandomlyReward;
import com.qeapi.quest.reward.EnchantSpecificReward;
import com.qeapi.quest.reward.UpgradeEnchantmentReward;
import com.qeapi.quest.reward.IncreaseEnchantSlotsReward;
import com.qeapi.quest.reward.IncreasePowerLevelReward;
import com.qeapi.quest.reward.LevelZSkillLevelReward;
import com.qeapi.quest.reward.LootTableReward;
import com.qeapi.quest.reward.OperationBundleReward;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.reward.RepairItemReward;
import com.qeapi.quest.reward.SetQuestGroupReward;
import com.qeapi.quest.reward.SkillExperienceReward;
import com.qeapi.quest.reward.SkillLevelReward;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
import com.qeapi.quest.reward.StatusEffectReward;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.WeakHashMap;

public final class RewardIcons {

    public static final ResourceLocation DEFAULT_ICON = QuestAPI.id("textures/item/quest_item_default.png");
    private static final ResourceLocation POWER_LEVEL_ICON = ResourceLocation.fromNamespaceAndPath(
            "dungeon_difficulty", "textures/symbol/power_level.png");

    // Randomized reward functions roll on every call, so the display stack is cached per reward to avoid flicker.
    private static final Map<QuestReward, ItemStack> DISPLAY_ITEM_CACHE = new WeakHashMap<>();

    private RewardIcons() {}

    public static void render(GuiGraphics graphics, QuestReward reward, int x, int y, ItemStack replacement) {
        Minecraft minecraft = Minecraft.getInstance();
        if (replacement != null && !replacement.isEmpty()) {
            renderStack(graphics, replacement, x, y);
            return;
        }
        if (reward.textureOverrideId().isPresent()) {
            blit(graphics, reward.textureOverrideId().get(), x, y);
            return;
        }
        if (reward instanceof StatusEffectReward effectReward) {
            MobEffect effect = effectReward.getEffect();
            if (effect != null) {
                TextureAtlasSprite sprite = minecraft.getMobEffectTextures().get(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
                graphics.blit(x, y, 0, 16, 16, sprite);
                return;
            }
        } else if (reward instanceof SpellScrollReward spellScroll && SpellEngineClientCompat.isLoaded()) {
            graphics.renderItem(spellScroll.picksFromBook()
                    ? SpellEngineClientCompat.bookScrollItemStack(spellScroll)
                    : SpellEngineClientCompat.genericScrollItemStack(spellScroll.pool()), x, y);
            return;
        } else if (reward instanceof LevelZSkillLevelReward levelZSkill && LevelZCompat.isLoaded()) {
            blit(graphics, LevelZCompat.skillIcon(levelZSkill.skillId()), x, y);
            return;
        } else if (reward instanceof RepairItemReward) {
            blit(graphics, RepairItemReward.DEFAULT_TEXTURE, x, y);
            return;
        } else if (reward instanceof IncreaseEnchantSlotsReward) {
            blit(graphics, IncreaseEnchantSlotsReward.DEFAULT_TEXTURE, x, y);
            return;
        } else if (reward instanceof IncreasePowerLevelReward && ModCompatUtil.isModLoaded("dungeon_difficulty")) {
            blit(graphics, POWER_LEVEL_ICON, x, y);
            return;
        } else if (reward instanceof EnchantRandomlyReward || reward instanceof EnchantSpecificReward
                || reward instanceof UpgradeEnchantmentReward) {
            graphics.renderItem(new ItemStack(Items.ENCHANTED_BOOK), x, y);
            return;
        } else if (reward instanceof SpellBindReward spellBind && SpellEngineClientCompat.isLoaded() && minecraft.player != null) {
            if (spellBind.spellId().isPresent()) {
                blit(graphics, SpellEngineClientCompat.iconTexture(spellBind.spellId().get()), x, y);
            } else {
                graphics.renderItem(SpellEngineClientCompat.genericSpellBookItemStack(spellBind.spellPool().orElseThrow()), x, y);
            }
            return;
        } else if (reward instanceof SkillExperienceReward || reward instanceof SkillLevelReward
                || reward instanceof SetQuestGroupReward || reward instanceof LevelZSkillLevelReward) {
            graphics.renderItem(new ItemStack(Items.EXPERIENCE_BOTTLE), x, y);
            return;
        } else if (reward instanceof OperationBundleReward bundle) {
            if (bundle.operations().isEmpty()) {
                blit(graphics, RepairItemReward.DEFAULT_TEXTURE, x, y);
            } else {
                render(graphics, (QuestReward) bundle.operations().get(0), x, y, null);
            }
            return;
        }

        ItemStack displayItem = displayItem(reward);
        if (!displayItem.isEmpty()) {
            renderStack(graphics, displayItem, x, y);
        } else if (reward.getDisplayTexture().isPresent()) {
            blit(graphics, reward.getDisplayTexture().get(), x, y);
        } else {
            blit(graphics, DEFAULT_ICON, x, y);
        }
    }

    public static ItemStack displayItem(QuestReward reward) {
        return DISPLAY_ITEM_CACHE.computeIfAbsent(reward, r -> {
            var level = Minecraft.getInstance().level;
            return r.getDisplayItem(level != null ? level.registryAccess() : null).orElse(ItemStack.EMPTY);
        });
    }

    public static boolean isItemReward(QuestReward reward) {
        return reward.textureOverrideId().isEmpty() && !(reward instanceof LootTableReward)
                && !(reward instanceof OperationBundleReward) && !displayItem(reward).isEmpty();
    }

    private static void renderStack(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.renderItem(stack, x, y);
        graphics.renderItemDecorations(Minecraft.getInstance().font, stack, x, y);
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y) {
        graphics.blit(texture, x, y, 0, 0, 16, 16, 16, 16);
    }
}
