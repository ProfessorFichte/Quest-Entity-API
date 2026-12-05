# Compatibility

Quest API has five optional integrations. Each one is compiled against but never bundled or required. If a mod isn't loaded, the matching task, reward or requirement does nothing. It logs a warning and never crashes.

## Spell Engine

Needs version 1.10.7 or newer. The Fabric mod declares older versions as breaking.

- Tasks: `spell_engine:spell_cast`, `spell_engine:spell_bind`, `spell_engine:spell_pool_complete`
- Spell filters on `entity_kill`, `deal_damage_amount` and `do_healing_amount`. These match the exact spell during its impact. For things like damage over time, they match the player's last spell for 2 seconds after it.
- Rewards: `spell_engine:spell_scroll` and `spell_engine:spell_bind`
- For `spell_scroll`, set `pool` to the scroll tag, for example `spell_scroll/frost`, not the book tag

## Pufferfish's Skills

- Rewards: `puffish_skills:skill_experience` and `puffish_skills:skill_level`
- Its category icons can't be read across mods, so set `texture_override_id` to the skill tree's own icon

## Dungeon Difficulty

- `set_power_level` item function
- `dungeon_difficulty:increase_power_level` reward
- `min_power_level` on `entity_kill` (mob scaling), `find_structure` and `visit_biome` (location scaling)

## Enchant Limiter

- Reward: `enchant_limiter:increase_enchant_slots`

## LevelZ

- Requirement: `levelz:has_levelz_skill`
- Reward: `levelz:levelz_skill_level`
- Skill icons are used automatically, so no `texture_override_id` is needed

## Villager Names

Quest givers use the names this mod gives villagers. Villager Names sets the vanilla custom name, and Quest API uses that name when it is loaded.
