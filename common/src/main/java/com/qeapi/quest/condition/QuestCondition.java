package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A rule the player has to keep while the quest is active. Breaking it fails the quest, the progress is lost.
 * Most conditions react to {@link ConditionEvent}s: {@link #measure} says how much an event counts, the quest fails
 * once the total is above {@link #limit}.
 */
public interface QuestCondition {

    Map<ResourceLocation, MapCodec<? extends QuestCondition>> CONDITION_TYPES = new ConcurrentHashMap<>();

    Codec<QuestCondition> CODEC = Codec.lazyInitialized(() ->
            ResourceLocation.CODEC.dispatch(
                    "condition",
                    QuestCondition::getTypeId,
                    id -> {
                        MapCodec<? extends QuestCondition> codec = CONDITION_TYPES.get(id);
                        if (codec == null) {
                            throw new IllegalArgumentException("Unknown condition type: " + id);
                        }
                        return codec;
                    }
            )
    );

    ResourceLocation getTypeId();

    ConditionSettings settings();

    QuestCondition withSettings(ConditionSettings settings);

    default QuestCondition startWithFirstProgress() {
        return withSettings(settings().startWithFirstProgress());
    }

    default QuestCondition untilClaimed() {
        return withSettings(settings().untilClaimed());
    }

    default QuestCondition withTexture(ResourceLocation texture) {
        return withSettings(settings().withTexture(texture));
    }

    Component getDisplayText();

    /** 16x16 icon, or several of them below each other if {@link #getTextureFrames()} is above 1. */
    default ResourceLocation getDisplayTexture() {
        return settings().textureOverrideId().orElseGet(() ->
                getTypeId().withPath(path -> "textures/gui/icons/conditions/" + path + ".png"));
    }

    default int getTextureFrames() {
        return 1;
    }

    default int getTextureFrame(int elapsedSeconds) {
        return 0;
    }

    /** Icons for the tooltip of the condition, without any there is no tooltip. Only called on the client. */
    default ConditionPreview getPreview() {
        return ConditionPreview.EMPTY;
    }

    /** Label for the used and allowed amount in the quest tracker. */
    default Optional<Component> getTrackerText() {
        return Optional.empty();
    }

    /** Short reason for the "Quest failed" message, for example "you died". */
    default Component getFailureMessage() {
        return Component.translatable("condition." + getTypeId().getNamespace() + "." + getTypeId().getPath() + ".failure");
    }

    /** How much the event counts against this condition, 0 if it doesn't matter. */
    default float measure(ServerPlayer player, ConditionEvent event) {
        return 0;
    }

    /** The new total after an event. Override it instead of measure if the total can also go down. */
    default float update(ConditionContext context, ConditionEvent event, float total) {
        return total + measure(context.player(), event);
    }

    /** Return true to stop all task progress for now instead of failing the quest. Also called on the client. */
    default boolean pausesProgress(Player player) {
        return false;
    }

    /** The total that is still allowed. Also called on the client. */
    default float limit(Player player) {
        return 0;
    }

    /** Seconds left, the quest fails at 0. Empty for conditions without a timer. Also called on the client. */
    default Optional<Integer> remainingSeconds(int elapsedSeconds, float total) {
        return Optional.empty();
    }

    static <T extends QuestCondition> void registerType(ResourceLocation id, MapCodec<T> codec) {
        if (CONDITION_TYPES.put(id, codec) != null) {
            QuestAPI.LOGGER.warn("Quest type {} registered twice, the later one wins", id);
        }
    }

    static void registerBuiltInTypes() {
        registerType(NoDeathCondition.TYPE_ID, NoDeathCondition.CODEC);
        registerType(TimeLimitCondition.TYPE_ID, TimeLimitCondition.CODEC);
        registerType(MaxDamageCondition.TYPE_ID, MaxDamageCondition.CODEC);
        registerType(MaxHealingCondition.TYPE_ID, MaxHealingCondition.CODEC);
        registerType(MinHealthCondition.TYPE_ID, MinHealthCondition.CODEC);
        registerType(NoItemUseCondition.TYPE_ID, NoItemUseCondition.CODEC);
        registerType(NoBlockCondition.PLACE_ID, NoBlockCondition.PLACE_CODEC);
        registerType(NoBlockCondition.BREAK_ID, NoBlockCondition.BREAK_CODEC);
        registerType(NoSpellCastCondition.TYPE_ID, NoSpellCastCondition.CODEC);
        registerType(NoStatusEffectCondition.TYPE_ID, NoStatusEffectCondition.CODEC);
        registerType(NoEntityHarmCondition.KILL_ID, NoEntityHarmCondition.KILL_CODEC);
        registerType(NoEntityHarmCondition.DAMAGE_ID, NoEntityHarmCondition.DAMAGE_CODEC);
        registerType(NoBlockCondition.OPEN_ID, NoBlockCondition.OPEN_CODEC);
        registerType(StayInAreaCondition.TYPE_ID, StayInAreaCondition.CODEC);
        registerType(KillOnlyWithCondition.TYPE_ID, KillOnlyWithCondition.CODEC);
        registerType(MaxArmorCondition.TYPE_ID, MaxArmorCondition.CODEC);
        registerType(NoSleepCondition.TYPE_ID, NoSleepCondition.CODEC);
        registerType(NoTradingCondition.TYPE_ID, NoTradingCondition.CODEC);
        registerType(ProtectEntityCondition.TYPE_ID, ProtectEntityCondition.CODEC);
        registerType(TimeOfDayCondition.TYPE_ID, TimeOfDayCondition.CODEC);
        registerType(SoloCondition.TYPE_ID, SoloCondition.CODEC);
        registerType(StayUndetectedCondition.TYPE_ID, StayUndetectedCondition.CODEC);
        registerType(NoMovementCondition.TYPE_ID, NoMovementCondition.CODEC);
        registerType(KillStreakCondition.TYPE_ID, KillStreakCondition.CODEC);
        registerType(KeepItemCondition.TYPE_ID, KeepItemCondition.CODEC);
        registerType(MinFoodCondition.TYPE_ID, MinFoodCondition.CODEC);
    }
}
