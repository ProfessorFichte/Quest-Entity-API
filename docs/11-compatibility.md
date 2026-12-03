# Compatibility

Five optional integrations, each compiled against but never bundled or required. Spell Engine needs at least 1.10.7. If the mod isn't
loaded, the relevant task/reward/requirement simply no-ops (logs a warning, never crashes).

- **Spell Engine** - tasks `spell_cast`/`spell_bind`/`spell_pool_complete`; `entity_kill`/
  `deal_damage_amount`/`do_healing_amount` spell filters (the exact spell during its impact, and the
  player's last spell for 2 seconds after it for things like damage over time); rewards `spell_scroll` and `spell_bind`. For
  `spell_scroll`, point `pool` at the scroll tag (e.g. `spell_scroll/frost`), not the book tag.
- **Pufferfish's Skills** - rewards `skill_experience`/`skill_level`. Its category icons aren't
  queryable cross-mod, so set `texture_override_id` to the skill tree's own icon.
- **Dungeon Difficulty** - `set_power_level` item function; `increase_power_level` reward;
  `min_power_level` on `entity_kill` (mob scaling), `find_structure`/`visit_biome` (location scaling).
- **Enchant Limiter** - reward `increase_enchant_slots`.
- **LevelZ** - requirement `has_levelz_skill`, reward `levelz_skill_level`. Skill icons are used
  automatically (no `texture_override_id` needed).
