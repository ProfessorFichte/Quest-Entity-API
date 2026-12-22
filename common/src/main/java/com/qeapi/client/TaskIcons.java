package com.qeapi.client;

import com.mrpg_lib.api.hud.BadgeIcon;
import com.qeapi.QuestAPI;
import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.quest.task.ApplyStatusEffectTask;
import com.qeapi.quest.task.BrewPotionTask;
import com.qeapi.quest.task.BringItemTask;
import com.qeapi.quest.task.ConditionalDropTask;
import com.qeapi.quest.task.DeliverItemTask;
import com.qeapi.quest.task.EnchantingTask;
import com.qeapi.quest.task.EntityKillTask;
import com.qeapi.quest.task.ItemUsedTask;
import com.qeapi.quest.task.MineBlockTask;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.quest.task.RaidCompleteTask;
import com.qeapi.quest.task.SpellBindTask;
import com.qeapi.quest.task.SpellCastTask;
import com.qeapi.quest.task.SpellPoolCompleteTask;
import com.qeapi.quest.task.TrialSpawnerCompleteTask;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

import java.util.List;

public final class TaskIcons {
    private static final BadgeIcon DEFAULT_ICON = BadgeIcon.texture(
            ResourceLocation.fromNamespaceAndPath(QuestAPI.MOD_ID, "textures/item/quest_item_default.png"));

    private TaskIcons() {}

    public static BadgeIcon of(QuestTask task) {
        if (task.textureOverrideId().isPresent()) return BadgeIcon.texture(task.textureOverrideId().get());
        if (task instanceof BringItemTask bring) return item(bring.getDisplayStack());
        if (task instanceof ItemUsedTask used) return item(new ItemStack(BuiltInRegistries.ITEM.get(used.itemId())));
        if (task instanceof BrewPotionTask brew) return item(brew.getDisplayStack());
        if (task instanceof MineBlockTask) return item(new ItemStack(Items.IRON_PICKAXE));
        if (task instanceof EnchantingTask) return item(new ItemStack(Items.ENCHANTING_TABLE));
        if (task instanceof ConditionalDropTask drop) return item(drop.getDisplayStack());
        if (task instanceof DeliverItemTask deliver) return item(deliver.getDisplayStack());
        if (task instanceof SpellBindTask || task instanceof SpellPoolCompleteTask) {
            return item(SpellEngineClientCompat.isLoaded()
                    ? SpellEngineClientCompat.spellBindingTableItemStack() : new ItemStack(Items.BOOK));
        }
        if (task instanceof RaidCompleteTask) return effect(MobEffects.RAID_OMEN);
        if (task instanceof TrialSpawnerCompleteTask) return effect(MobEffects.TRIAL_OMEN);
        if (task instanceof ApplyStatusEffectTask effectTask && !effectTask.effectIds().isEmpty()) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(effectTask.effectIds().get(0));
            return effect == null ? DEFAULT_ICON : effect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
        }
        if (task instanceof SpellCastTask cast && SpellEngineClientCompat.isLoaded()) {
            ResourceLocation spellId = spellOf(cast);
            if (spellId != null) return BadgeIcon.texture(SpellEngineClientCompat.iconTexture(spellId));
            if (!cast.spellSchools().isEmpty()) return BadgeIcon.texture(SpellEngineClientCompat.SCHOOL_GENERIC_ICON);
            return DEFAULT_ICON;
        }
        if (task instanceof EntityKillTask kill) {
            for (ResourceLocation id : kill.entityIds()) {
                SpawnEggItem egg = BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(SpawnEggItem::byId).orElse(null);
                if (egg != null) return item(new ItemStack(egg));
            }
        }
        if (task.getDisplayTexture().isPresent()) return BadgeIcon.texture(task.getDisplayTexture().get());
        return DEFAULT_ICON;
    }

    private static ResourceLocation spellOf(SpellCastTask cast) {
        if (!cast.spellIds().isEmpty()) return cast.spellIds().get(0);
        Minecraft minecraft = Minecraft.getInstance();
        if (!cast.spellPools().isEmpty() && minecraft.level != null) {
            List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, cast.spellPools().get(0));
            if (!spells.isEmpty()) return spells.get(0);
        }
        return null;
    }

    private static BadgeIcon item(ItemStack stack) {
        return stack.isEmpty() ? DEFAULT_ICON : BadgeIcon.item(stack);
    }

    private static BadgeIcon effect(Holder<MobEffect> effect) {
        ResourceLocation id = effect.unwrapKey().map(key -> key.location()).orElse(null);
        if (id == null) return DEFAULT_ICON;
        return BadgeIcon.effect(id);
    }
}
