package ru.foltinium.korrium.config;

import com.projectkorra.projectkorra.Element;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AbilityTexts {
    private static final Map<Class<?>, String[]> CACHE = new ConcurrentHashMap<>();

    public static String getDescription(Element element, Class<?> abilityClass) {
        return load(element, abilityClass)[0];
    }

    public static String getInstructions(Element element, Class<?> abilityClass) {
        return load(element, abilityClass)[1];
    }

    private static String[] load(Element element, Class<?> abilityClass) {
        return CACHE.computeIfAbsent(abilityClass, clazz -> {
            String elementName = capitalize(element.getName());
            String path = "Korrium." + elementName + "." + clazz.getSimpleName() + ".";
            FileConfiguration config = ConfigManager.getConfig();

            return new String[] {
                    config.getString(path + "Description", ""),
                    config.getString(path + "Instructions", ""),
            };
        });
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;

        return Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase();
    }

    private AbilityTexts() {}
}
