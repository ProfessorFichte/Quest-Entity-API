package com.qeapi.config;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import me.shedaniel.cloth.clothconfig.shadowed.blue.endless.jankson.Comment;

@Config(name = "quest_api/visual-client")
public class QuestAPIVisualConfig implements ConfigData {

    @Comment("Show the tracked quest as a panel on the HUD.")
    @ConfigEntry.Gui.Tooltip
    public boolean show_quest_tracker = true;

    @Comment("Reveal quest text (the quest description pane, and overworld speech text) one character at a time the first time it's shown in a client session.")
    @ConfigEntry.Gui.Tooltip
    public boolean text_typewriter_enabled = true;

    @Comment("Milliseconds per revealed character for the typewriter effect.")
    @ConfigEntry.Gui.Tooltip
    public int text_typewriter_speed_ms = 30;

    @Comment("How far above the entity's own height (on top of its hitbox) the quest state marker floats, in blocks.")
    @ConfigEntry.Gui.Tooltip
    public float quest_marker_height_offset = 0.6f;

    @Comment("Render scale of the quest state marker (the red/grey/green/checkmark icon above quest givers).")
    @ConfigEntry.Gui.Tooltip
    public float quest_marker_scale = 0.4f;

    @Comment("Show a marker above mobs you still have to kill for an active quest.")
    @ConfigEntry.Gui.Tooltip
    public boolean kill_marker_enabled = true;

    @Comment("How far above the entity's own height the floating bring-item delivery icon sits, in blocks.")
    @ConfigEntry.Gui.Tooltip
    public float delivery_item_height_offset = 0.6f;

    @Comment("Space between a visible name tag and the quest marker or delivery icon above it, in blocks.")
    @ConfigEntry.Gui.Tooltip
    public float name_tag_icon_gap = 0.35f;

    @Comment("Render scale of the floating bring-item delivery icon.")
    @ConfigEntry.Gui.Tooltip
    public float delivery_item_scale = 0.5f;

    @Comment("Draw a dark drop shadow behind the quest state marker.")
    @ConfigEntry.Gui.Tooltip
    public boolean quest_marker_shadow_enabled = true;

    @Comment("Opacity of the quest marker's drop shadow, from 0 (invisible) to 1 (solid black).")
    @ConfigEntry.Gui.Tooltip
    public float quest_marker_shadow_opacity = 0.3f;

    @Comment("How far the drop shadow is offset down and to the right of the marker.")
    @ConfigEntry.Gui.Tooltip
    public float quest_marker_shadow_offset = 0.05f;

    @Comment("Render a line of speech-like text in the world below a quest giver's marker, announcing that it has a quest available or ready to claim.")
    @ConfigEntry.Gui.Tooltip
    public boolean overworld_text_enabled = true;

    @Comment("Gap between the bottom of the quest state marker and the top of the overworld text, in blocks.")
    @ConfigEntry.Gui.Tooltip
    public float overworld_text_marker_gap = 0.15f;

    @Comment("How long the overworld text takes to fade out once its visible time is up, in milliseconds. 0 disables the fade (hides instantly).")
    @ConfigEntry.Gui.Tooltip
    public int overworld_text_fade_ms = 1000;

    @Comment("Draw a soft black shadow behind the overworld text, so it stays readable over any background.")
    @ConfigEntry.Gui.Tooltip
    public boolean overworld_text_shadow_enabled = true;

    @Comment("Offset of the overworld text's shadow (down and to the right), in font-space units. Keep this small, values above ~1 detach the shadow from the text.")
    @ConfigEntry.Gui.Tooltip
    public float overworld_text_shadow_offset = 0.6f;

    @Comment("Opacity of the overworld text's shadow, from 0 (invisible) to 1 (solid black).")
    @ConfigEntry.Gui.Tooltip
    public float overworld_text_shadow_opacity = 0.5f;

    public static void register() {
        AutoConfig.register(QuestAPIVisualConfig.class, JanksonConfigSerializer::new);
    }

    public static QuestAPIVisualConfig get() {
        return AutoConfig.getConfigHolder(QuestAPIVisualConfig.class).getConfig();
    }
}
