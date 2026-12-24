package com.qeapi.quest.condition;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Something that happened to a player with an active quest. Other mods can add events and post them through QuestConditionHandler.post. */
public interface ConditionEvent {

    /** Posted once per second. */
    record Second() implements ConditionEvent {}

    record Died() implements ConditionEvent {}

    /** The amount is what health and absorption really lost. */
    record DamageTaken(DamageSource source, float amount) implements ConditionEvent {}

    /** The amount is the health really gained. Natural means regeneration from food or peaceful difficulty. */
    record Healed(float amount, boolean natural) implements ConditionEvent {}

    /** Dealt by the player to another living entity. */
    record DamageDealt(LivingEntity target, float amount) implements ConditionEvent {}

    record EntityKilled(LivingEntity entity, DamageSource source) implements ConditionEvent {}

    /** Any entity but a player died, no matter why. Posted to all players. */
    record EntityDied(LivingEntity entity) implements ConditionEvent {}

    record Traded(AbstractVillager merchant) implements ConditionEvent {}

    /** Sprinting and the like are posted every tick while they last. */
    record Moved(NoMovementCondition.Movement movement) implements ConditionEvent {}

    record ItemUsed(ItemStack stack) implements ConditionEvent {}

    record BlockPlaced(BlockState state, BlockPos pos) implements ConditionEvent {}

    record BlockBroken(BlockState state, BlockPos pos) implements ConditionEvent {}

    /** The block opened a menu. Storage means it holds items, like a chest. */
    record BlockOpened(BlockState state, BlockPos pos, boolean storage) implements ConditionEvent {}

    record SpellCast(ResourceLocation spellId) implements ConditionEvent {}

    record EffectReceived(MobEffectInstance effect, @Nullable Entity source) implements ConditionEvent {}
}
