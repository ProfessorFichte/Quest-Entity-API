package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.SpellEngineCompat;
import com.qeapi.util.FlexibleListCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Needs Spell Engine. A spell is forbidden if any of the lists matches, without lists every spell is. */
public record NoSpellCastCondition(List<ResourceLocation> spellIds, List<ResourceLocation> spellPools, List<ResourceLocation> spellSchools,
                                   List<String> impactTypes, ConditionSettings settings) implements QuestCondition {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("no_spell_cast");

    public static final MapCodec<NoSpellCastCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("spell_ids", List.of())
                            .forGetter(NoSpellCastCondition::spellIds),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("spell_pools", List.of())
                            .forGetter(NoSpellCastCondition::spellPools),
                    FlexibleListCodec.listOrSingle(ResourceLocation.CODEC).optionalFieldOf("spell_schools", List.of())
                            .forGetter(NoSpellCastCondition::spellSchools),
                    FlexibleListCodec.listOrSingle(Codec.STRING).optionalFieldOf("impact_types", List.of())
                            .forGetter(NoSpellCastCondition::impactTypes),
                    ConditionSettings.MAP_CODEC.forGetter(NoSpellCastCondition::settings)
            ).apply(instance, NoSpellCastCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new NoSpellCastCondition(spellIds, spellPools, spellSchools, impactTypes, settings);
    }

    @Override
    public ConditionPreview getPreview() {
        return ConditionPreview.ofSpells(spellIds, spellPools);
    }

    @Override
    public Component getDisplayText() {
        List<Component> names = new ArrayList<>();
        spellIds.forEach(id -> names.add(ConditionNames.spell(id)));
        spellPools.forEach(id -> names.add(ConditionNames.translated("tag.spell", id)));
        spellSchools.forEach(id -> names.add(ConditionNames.spellSchool(id)));
        impactTypes.forEach(type -> names.add(Component.translatableWithFallback(
                "condition.quest_api.spell_impact." + type.toLowerCase(Locale.ROOT), type)));
        return names.isEmpty() ? Component.translatable("condition.quest_api.no_spell_cast")
                : Component.translatable("condition.quest_api.no_spell_cast.list", ConditionNames.join(names));
    }

    @Override
    public float measure(ServerPlayer player, ConditionEvent event) {
        return event instanceof ConditionEvent.SpellCast cast && SpellEngineCompat.isLoaded() && matches(player, cast.spellId()) ? 1 : 0;
    }

    private boolean matches(ServerPlayer player, ResourceLocation spellId) {
        boolean anySelector = !spellIds.isEmpty() || !spellPools.isEmpty() || !spellSchools.isEmpty();
        if (!anySelector && impactTypes.isEmpty()) return true;
        return anySelector && SpellEngineCompat.matchesSelector(player.serverLevel(), spellId, spellIds, spellPools, spellSchools)
                || SpellEngineCompat.hasImpact(player.serverLevel(), spellId, impactTypes);
    }
}
