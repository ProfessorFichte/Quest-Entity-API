package com.qeapi.compat;

import com.qeapi.QuestAPI;
import com.qeapi.event.QuestEventHandler;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.SpellDataComponents;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.event.SpellBindingEvents;
import net.spell_engine.api.spell.event.SpellEvents;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.item.ScrollItem;
import net.spell_engine.item.SpellEngineItems;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Server/common side only: spell lookup, the cast event hook, and the recent-cast correlation
// cache for EntityKillTask's spell-kill heuristic. Client rendering helpers live in
// SpellEngineClientCompat instead, since a dedicated server never has Spell Engine's client
// classes. All direct references to Spell Engine live in this file - callers must check isLoaded() first.
public final class SpellEngineCompat {

    private static final String MOD_ID = "spell_engine";

    // Fallback for effects that happen after the impact, like a damage over time effect.
    // During an impact the exact spell is known, see enterImpact.
    private static final long RECENT_CAST_WINDOW_TICKS = 40;

    private static final Map<UUID, RecentCast> RECENT_CASTS = new HashMap<>();

    private static final ThreadLocal<ActiveImpact> ACTIVE_IMPACT = new ThreadLocal<>();

    private static final Set<ResourceLocation> WARNED_EMPTY_POOLS = new HashSet<>();

    private record RecentCast(ResourceLocation spellId, long tick) {}

    private record ActiveImpact(UUID player, ResourceLocation spellId, ActiveImpact previous) {}

    private SpellEngineCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded(MOD_ID);
    }

    // call once during platform init, guarded by isLoaded()
    public static void registerCastListener() {
        SpellEvents.SPELL_CAST.register(args -> {
            if (!(args.caster() instanceof ServerPlayer player)) {
                return;
            }
            Optional<ResourceLocation> spellId = args.spell().unwrapKey().map(key -> key.location());
            if (spellId.isEmpty()) {
                QuestAPI.LOGGER.warn("[SpellEngineCompat] SPELL_CAST fired for {} but spell holder has no key (unwrapKey empty): {}",
                        player.getName().getString(), args.spell());
                return;
            }

            RECENT_CASTS.put(player.getUUID(), new RecentCast(spellId.get(), player.level().getGameTime()));
            // passive procs (on hit, on damage taken, ...) fire as TRIGGER: they still credit damage and kills
            // through RECENT_CASTS, but only a spell the player actively casts counts for spell_cast tasks
            if (args.action() == SpellCast.Action.TRIGGER) {
                QuestAPI.LOGGER.debug("[SpellEngineCompat] Ignored passive trigger: player={}, spell={}", player.getName().getString(), spellId.get());
                return;
            }
            QuestAPI.LOGGER.debug("[SpellEngineCompat] Recorded cast: player={}, spell={}", player.getName().getString(), spellId.get());
            QuestEventHandler.onSpellCast(player, spellId.get());
        });
        SpellBindingEvents.SPELL_BOUND.register(args -> {
            if (args.player() instanceof ServerPlayer player) {
                args.spell().unwrapKey().ifPresent(key ->
                        QuestEventHandler.onSpellBound(player, key.location(), args.poolId(), args.isComplete()));
            }
        });
    }

    public static void enterImpact(Entity caster, Holder<Spell> spell) {
        ActiveImpact previous = ACTIVE_IMPACT.get();
        ResourceLocation spellId = spell.unwrapKey().map(key -> key.location()).orElse(null);
        if (caster instanceof ServerPlayer player && spellId != null) {
            ACTIVE_IMPACT.set(new ActiveImpact(player.getUUID(), spellId, previous));
            RECENT_CASTS.put(player.getUUID(), new RecentCast(spellId, player.level().getGameTime()));
        } else {
            ACTIVE_IMPACT.set(new ActiveImpact(null, null, previous));
        }
    }

    public static void exitImpact() {
        ActiveImpact current = ACTIVE_IMPACT.get();
        if (current == null || current.previous() == null) {
            ACTIVE_IMPACT.remove();
        } else {
            ACTIVE_IMPACT.set(current.previous());
        }
    }

    public static void forgetPlayer(UUID playerId) {
        RECENT_CASTS.remove(playerId);
    }

    private static Optional<ResourceLocation> activeImpactSpell(UUID playerId) {
        ActiveImpact impact = ACTIVE_IMPACT.get();
        return impact != null && playerId.equals(impact.player()) ? Optional.of(impact.spellId()) : Optional.empty();
    }

    // Best-effort: did this player cast the given spell within RECENT_CAST_WINDOW_TICKS?
    public static boolean recentlyCastSpell(UUID playerId, ResourceLocation spellId, long currentTick) {
        Optional<ResourceLocation> active = activeImpactSpell(playerId);
        if (active.isPresent()) return active.get().equals(spellId);
        RecentCast recent = RECENT_CASTS.get(playerId);
        if (recent == null) return false;
        return recent.spellId().equals(spellId) && (currentTick - recent.tick()) <= RECENT_CAST_WINDOW_TICKS;
    }

    // Unlike in_spell_id, in_spell_pool/in_spell_school don't know the exact spell up front and
    // need to test the cast spell against a selector via matchesSelector.
    public static Optional<ResourceLocation> recentCastSpellId(UUID playerId, long currentTick) {
        Optional<ResourceLocation> active = activeImpactSpell(playerId);
        if (active.isPresent()) return active;
        RecentCast recent = RECENT_CASTS.get(playerId);
        if (recent == null) {
            QuestAPI.LOGGER.debug("[SpellEngineCompat] recentCastSpellId: no cast ever recorded for player {}", playerId);
            return Optional.empty();
        }
        long age = currentTick - recent.tick();
        if (age > RECENT_CAST_WINDOW_TICKS) {
            QuestAPI.LOGGER.debug("[SpellEngineCompat] recentCastSpellId: last cast {} by {} is {} ticks old (window is {})",
                    recent.spellId(), playerId, age, RECENT_CAST_WINDOW_TICKS);
            return Optional.empty();
        }
        return Optional.of(recent.spellId());
    }

    // Matches spell_ids (exact), spell_pools (tag membership), or spell_schools, any match wins.
    // Matches everything if all three are empty.
    public static boolean matchesSelector(ServerLevel level, ResourceLocation castSpellId,
                                           List<ResourceLocation> spellIds,
                                           List<ResourceLocation> spellPools,
                                           List<ResourceLocation> spellSchools) {
        if (spellIds.isEmpty() && spellPools.isEmpty() && spellSchools.isEmpty()) {
            return true;
        }

        if (spellIds.stream().anyMatch(castSpellId::equals)) {
            return true;
        }

        if (!spellPools.isEmpty()) {
            Optional<Holder.Reference<Spell>> castSpell = SpellRegistry.from(level).getHolder(castSpellId);
            for (ResourceLocation pool : spellPools) {
                if (castSpell.isPresent() && castSpell.get().is(TagKey.create(SpellRegistry.KEY, pool))) {
                    return true;
                }
                if (WARNED_EMPTY_POOLS.add(pool) && SpellRegistry.entries(level, pool).isEmpty()) {
                    QuestAPI.LOGGER.warn("[SpellEngineCompat] Spell pool {} resolved to 0 spells - " +
                            "check the tag exists (data/{}/tags/spell/{}.json) and is loaded", pool,
                            pool.getNamespace(), pool.getPath());
                }
            }
        }

        if (!spellSchools.isEmpty()) {
            Registry<Spell> registry = SpellRegistry.from(level);
            Spell spell = registry.get(castSpellId);
            if (spell != null && spell.school != null && spellSchools.contains(spell.school.id)) {
                return true;
            }
        }

        return false;
    }

    // Applies the chosen spell via Spell Engine's ScrollItem.applySpell, which sets up the spell
    // container, item model, rarity, and display name the way a naturally-found scroll would.
    // Returns ItemStack.EMPTY if no matching spell was found.
    @SuppressWarnings("unchecked")
    public static ItemStack createSpellScroll(ServerLevel level, Optional<ResourceLocation> spellId,
                                               Optional<ResourceLocation> pool, int tierMin, int tierMax,
                                               List<ResourceLocation> excludedSpells) {
        Registry<Spell> registry = SpellRegistry.from(level);

        Holder<Spell> chosen = null;
        if (spellId.isPresent()) {
            chosen = registry.getHolder(spellId.get()).map(h -> (Holder<Spell>) h).orElse(null);
        } else {
            List<Holder<Spell>> candidates = pool.isPresent()
                    ? SpellRegistry.entries(level, pool.get())
                    : registry.holders().map(h -> (Holder<Spell>) h).toList();

            List<Holder<Spell>> filtered = candidates.stream()
                    .filter(entry -> {
                        ResourceLocation id = entry.unwrapKey().map(key -> key.location()).orElse(null);
                        if (id == null || excludedSpells.contains(id)) return false;
                        int tier = entry.value().tier;
                        return tier >= tierMin && tier <= tierMax;
                    })
                    .toList();

            if (!filtered.isEmpty()) {
                chosen = filtered.get(level.getRandom().nextInt(filtered.size()));
            }
        }

        if (chosen == null) {
            QuestAPI.LOGGER.warn("[SpellScrollReward] No matching spell found for scroll reward (pool={}, tier {}-{})",
                    pool.map(ResourceLocation::toString).orElse("any"), tierMin, tierMax);
            return ItemStack.EMPTY;
        }

        Holder<Spell> finalChosen = chosen;
        ItemStack scroll = new ItemStack(SpellEngineItems.SCROLL.get());
        TagKey<Spell> resolvedPool = pool.map(p -> TagKey.create(SpellRegistry.KEY, p))
                .orElseGet(() -> ScrollItem.resolveSpellPool(level, finalChosen));
        ScrollItem.applySpell(scroll, finalChosen, resolvedPool);
        return scroll;
    }

    // Scroll display name for a pool (e.g. "Frost Spell Scroll"), via Spell Engine's
    // translation-key convention (item.<namespace>.<pool_path>, see ScrollItem.onSpellAdded).
    public static Component scrollDisplayName(ResourceLocation poolId) {
        return Component.translatable(ScrollItem.translationKeyForPool(poolId));
    }

    private static List<String> boundSpells(ItemStack stack, boolean clearExisting) {
        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        return container == null || clearExisting ? List.of() : container.spell_ids();
    }

    private static List<ResourceLocation> unboundSpellsInPool(Level level, ResourceLocation pool, List<String> bound) {
        List<ResourceLocation> spells = new ArrayList<>();
        for (Holder<Spell> entry : SpellRegistry.entries(level, pool)) {
            entry.unwrapKey().map(key -> key.location())
                    .filter(id -> !bound.contains(id.toString()))
                    .ifPresent(spells::add);
        }
        return spells;
    }

    // Runs on the client too, for the item picker.
    public static boolean canBindSpell(Level level, ItemStack stack, Optional<ResourceLocation> spellId,
                                       Optional<ResourceLocation> spellPool, boolean clearExisting, Optional<Integer> maxSpellCap) {
        List<String> bound = boundSpells(stack, clearExisting);
        if (maxSpellCap.isPresent() && bound.size() >= maxSpellCap.get()) return false;
        if (spellId.isPresent()) return !bound.contains(spellId.get().toString());
        return spellPool.isPresent() && !unboundSpellsInPool(level, spellPool.get(), bound).isEmpty();
    }

    // Same sequence Spell Engine's own SpellBindRandomlyLootFunction uses. With a pool the spell is rolled
    // from the ones the item doesn't have yet. Returns false if no spell could be resolved.
    public static boolean bindSpellToItem(ServerLevel level, ItemStack stack, Optional<ResourceLocation> fixedSpellId,
                                          Optional<ResourceLocation> spellPool, boolean clearExisting) {
        ResourceLocation spellId = fixedSpellId.orElse(null);
        if (spellId == null && spellPool.isPresent()) {
            List<ResourceLocation> candidates = unboundSpellsInPool(level, spellPool.get(), boundSpells(stack, clearExisting));
            if (!candidates.isEmpty()) {
                spellId = candidates.get(level.getRandom().nextInt(candidates.size()));
            }
        }
        if (spellId == null) {
            QuestAPI.LOGGER.warn("[SpellBindReward] No spell left to bind from pool {}", spellPool.orElse(null));
            return false;
        }

        Registry<Spell> registry = SpellRegistry.from(level);
        Optional<Holder.Reference<Spell>> holder = registry.getHolder(spellId);
        if (holder.isEmpty()) {
            QuestAPI.LOGGER.warn("[SpellBindReward] Spell {} not found", spellId);
            return false;
        }

        SpellContainer existingContainer = SpellContainerHelper.containerFromItemStack(stack);
        SpellContainer container = existingContainer != null ? existingContainer : SpellContainer.EMPTY;

        if (clearExisting) {
            // copyWith(List.of()), not SpellContainer.EMPTY - access/pool/max_spell_count/slot are
            // the item's own spellcasting capability, not "existing spells", and resetting to EMPTY
            // used to zero those out too, leaving the item unable to cast anything.
            container = container.copyWith(List.of());
        } else if (container.spell_ids().contains(spellId.toString())) {
            return true; // already bound
        }

        container = container.withAdditionalSpell(List.of(spellId.toString()));
        List<String> sortedSpellIds = SpellContainerHelper.sortedSpells(level, container.spell_ids());
        container = container.copyWith(sortedSpellIds);

        stack.set(SpellDataComponents.SPELL_CONTAINER, container);
        return true;
    }
}
