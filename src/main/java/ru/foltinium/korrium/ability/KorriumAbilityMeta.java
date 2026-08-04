package ru.foltinium.korrium.ability;

import com.projectkorra.projectkorra.Element;
import ru.foltinium.korrium.config.AbilityTexts;

public interface KorriumAbilityMeta {
    Element getElement();

    default String getDescription() {
        return AbilityTexts.getDescription(getElement(), getClass());
    }

    default String getInstructions() {
        return AbilityTexts.getInstructions(getElement(), getClass());
    }
}
