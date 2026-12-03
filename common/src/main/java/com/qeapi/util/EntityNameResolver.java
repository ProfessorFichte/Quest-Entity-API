package com.qeapi.util;

import com.qeapi.compat.VillagerNamesCompat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;

// Resolves the display name used for the {entity_name} description/text placeholder.
public final class EntityNameResolver {

    private EntityNameResolver() {}

    public static String resolve(Entity entity) {
        if (entity == null) {
            return "";
        }
        if (VillagerNamesCompat.isLoaded()) {
            return VillagerNamesCompat.resolveName(entity);
        }
        if (!entity.hasCustomName() && entity instanceof Villager villager) {
            String professionName = resolveProfessionName(villager);
            if (professionName != null) {
                return professionName;
            }
        }
        return entity.getName().getString();
    }

    // Without Villager Names installed, an employed villager just reads as the generic "Villager" -
    // use its profession's own name instead ("Fletcher") when it has one, same lang-key convention
    // vanilla itself uses for professions (entity.<namespace>.villager.<profession>).
    private static String resolveProfessionName(Villager villager) {
        VillagerProfession profession = villager.getVillagerData().getProfession();
        if (profession == VillagerProfession.NONE) {
            return null;
        }
        ResourceLocation professionId = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession);
        if (professionId == null) {
            return null;
        }
        return Component.translatable("entity." + professionId.getNamespace() + ".villager." + professionId.getPath()).getString();
    }
}
