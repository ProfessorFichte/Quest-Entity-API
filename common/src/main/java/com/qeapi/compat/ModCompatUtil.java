package com.qeapi.compat;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Reflection so common needs no loader dependency. Cached, since some callers run on every heal.
public final class ModCompatUtil {

    private static final Map<String, Boolean> LOADED = new ConcurrentHashMap<>();

    private ModCompatUtil() {}

    public static boolean isModLoaded(String modId) {
        Boolean loaded = LOADED.computeIfAbsent(modId, ModCompatUtil::lookup);
        return loaded != null && loaded;
    }

    private static Boolean lookup(String modId) {
        try {
            Class<?> fabricLoader = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Object instance = fabricLoader.getMethod("getInstance").invoke(null);
            return (Boolean) fabricLoader.getMethod("isModLoaded", String.class).invoke(instance, modId);
        } catch (ReflectiveOperationException e) {
            try {
                Class<?> modList = Class.forName("net.neoforged.fml.ModList");
                Object instance = modList.getMethod("get").invoke(null);
                return instance == null ? null : (Boolean) modList.getMethod("isLoaded", String.class).invoke(instance, modId);
            } catch (ReflectiveOperationException e2) {
                return false;
            }
        }
    }

    public static boolean isDevelopmentEnvironment() {
        try {
            Class<?> fabricLoader = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Object instance = fabricLoader.getMethod("getInstance").invoke(null);
            return (Boolean) fabricLoader.getMethod("isDevelopmentEnvironment").invoke(instance);
        } catch (ReflectiveOperationException e) {
            try {
                Class<?> fmlLoader = Class.forName("net.neoforged.fml.loading.FMLLoader");
                return !(Boolean) fmlLoader.getMethod("isProduction").invoke(null);
            } catch (ReflectiveOperationException e2) {
                return false;
            }
        }
    }
}
