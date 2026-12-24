package com.qeapi.quest.condition;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.SpellEngineCompat;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Kills with anything else fail the quest. The entity filter limits which kills are looked at. */
public record KillOnlyWithCondition(ItemFilter weapons, List<ResourceLocation> spellIds, List<ResourceLocation> spellSchools,
                                    EntityFilter entities, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("kill_only_with");

    public static final MapCodec<KillOnlyWithCondition> CODEC = RecordCodecBuilder.<KillOnlyWithCondition>mapCodec(instance ->
            instance.group(
                    ItemFilter.MAP_CODEC.forGetter(KillOnlyWithCondition::weapons),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("spell_ids", List.of())
                            .forGetter(KillOnlyWithCondition::spellIds),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("spell_schools", List.of())
                            .forGetter(KillOnlyWithCondition::spellSchools),
                    EntityFilter.MAP_CODEC.forGetter(KillOnlyWithCondition::entities),
                    ConditionSettings.MAP_CODEC.forGetter(KillOnlyWithCondition::settings)
            ).apply(instance, KillOnlyWithCondition::new)
    ).validate(condition -> condition.weapons.isEmpty() && !condition.allowsSpells()
            ? DataResult.error(() -> "kill_only_with needs item_ids, item_tags, spell_ids or spell_schools") : DataResult.success(condition));

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new KillOnlyWithCondition(weapons, spellIds, spellSchools, entities, settings);
    }

    private boolean allowsSpells() {
        return !spellIds.isEmpty() || !spellSchools.isEmpty();
    }

    @Override
    public ConditionPreview getPreview() {
        return new ConditionPreview(entities.types(), weapons.items(), List.of(), spellIds, List.of());
    }

    @Override
    public Component getDisplayText() {
        List<Component> names = new ArrayList<>(weapons.names());
        spellIds.forEach(id -> names.add(ConditionNames.spell(id)));
        spellSchools.forEach(id -> names.add(ConditionNames.spellSchool(id)));
        return entities.isEmpty() ? Component.translatable("condition.quest_api.kill_only_with", ConditionNames.join(names))
                : Component.translatable("condition.quest_api.kill_only_with.list", entities.names(), ConditionNames.join(names));
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.EntityKilled killed && entities.matches(killed.entity())
                && !usedAllowedWeapon(killed) && !usedAllowedSpell(player) ? 1 : 0;
    }

    private boolean usedAllowedWeapon(ConditionEvent.EntityKilled killed) {
        ItemStack weapon = killed.source().getWeaponItem();
        return !weapons.isEmpty() && weapon != null && weapons.matches(weapon);
    }

    private boolean usedAllowedSpell(ServerPlayer player) {
        return allowsSpells() && SpellEngineCompat.isLoaded()
                && SpellEngineCompat.recentCastSpellId(player.getUUID(), player.level().getGameTime())
                .filter(spell -> SpellEngineCompat.matchesSelector(player.serverLevel(), spell, spellIds, List.of(), spellSchools)).isPresent();
    }
}
