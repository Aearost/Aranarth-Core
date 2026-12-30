package com.aearost.aranarthcore.enums;

/**
 * Used to differentiate the different months of Aranarth.
 */
public enum Month {
    IGNIVOR,
    AQUINVOR,
    VENTIVOR,
    FLORIVOR,
    AESTIVOR,
    CALORVOR,
    ARDORVOR,
    SOLARVOR,
    FOLLIVOR,
    STRIGAVOR,
    FAUNIVOR,
    UMBRAVOR,
    GLACIVOR,
    FRIGORVOR,
    OBSCURVOR;

    /**
     * Provides how many animals there are in the month compared to a regular one.
     *
     * @return The multiplier, from 0.25 to 3.
     */
    public double getAnimalSpawnMultiplier() {
        return switch (this) {
            case FAUNIVOR -> 3.00;
            case FOLLIVOR, STRIGAVOR -> 2.00;
            case ARDORVOR, SOLARVOR, CALORVOR -> 1.50;
            case AESTIVOR -> 1.25;
            case AQUINVOR, VENTIVOR, FLORIVOR, UMBRAVOR -> 1.00;
            case IGNIVOR -> 0.60;
            case GLACIVOR -> 0.50;
            case OBSCURVOR -> 0.40;
            case FRIGORVOR -> 0.25;
        };
    }

    /**
     * Provides how many monsters there are in the month compared to a regular one.
     *
     * @return The multiplier, from 0.5 to 1.65.
     */
    public double getMonsterSpawnMultiplier() {
        return switch (this) {
            case ARDORVOR -> 0.50;
            case CALORVOR, SOLARVOR -> 0.60;
            case AESTIVOR, FOLLIVOR -> 0.75;
            case STRIGAVOR -> 0.85;
            case FAUNIVOR -> 0.90;
            case AQUINVOR, VENTIVOR, FLORIVOR -> 1.00;
            case UMBRAVOR -> 1.15;
            case IGNIVOR -> 1.20;
            case OBSCURVOR -> 1.35;
            case GLACIVOR -> 1.40;
            case FRIGORVOR -> 1.65;
        };
    }
}
