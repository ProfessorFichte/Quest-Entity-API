package com.qeapi.quest.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;

/** Never fails the quest, the tasks just make no progress at the wrong time. */
public record TimeOfDayCondition(Time time, ConditionSettings settings) implements QuestCondition {

    public enum Time implements StringRepresentable {
        DAY("day"),
        NIGHT("night");

        public static final Codec<Time> CODEC = StringRepresentable.fromEnum(Time::values);
        private static final int DAY_LENGTH = 24000;
        private static final int NIGHT_START = 13000;
        private static final int NIGHT_END = 23000;
        private final String name;

        Time(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        boolean isAt(long dayTime) {
            long time = Math.floorMod(dayTime, DAY_LENGTH);
            return (time >= NIGHT_START && time < NIGHT_END) == (this == NIGHT);
        }
    }

    public static final ResourceLocation TYPE_ID = QuestAPI.id("time_of_day");

    public static final MapCodec<TimeOfDayCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Time.CODEC.fieldOf("time").forGetter(TimeOfDayCondition::time),
                    ConditionSettings.MAP_CODEC.forGetter(TimeOfDayCondition::settings)
            ).apply(instance, TimeOfDayCondition::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public QuestCondition withSettings(ConditionSettings settings) {
        return new TimeOfDayCondition(time, settings);
    }

    @Override
    public Component getDisplayText() {
        return Component.translatable("condition.quest_api.time_of_day." + time.getSerializedName());
    }

    @Override
    public boolean pausesProgress(Player player) {
        return !time.isAt(player.level().getDayTime());
    }
}
