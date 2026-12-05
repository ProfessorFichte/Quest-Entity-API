# Compatibility Notes

Optional integrations are compiled against but never bundled or required. Quest API doesn't crash when one is missing.

- If an optional mod isn't loaded, the task, reward or requirement that depends on it does nothing. It logs a warning instead.
- Use `required_mod` in quest JSON for content that only makes sense with another mod. The quest is then only offered if that mod ID is loaded.
- Spell Engine needs version 1.10.7 or newer. The Fabric mod declares older versions as breaking.
- Other mods can add their own task, reward and requirement types. See [Custom Tasks, Rewards and Requirements](Custom-Types).
- For what each integration adds, see [Compatibility](Compatibility).
