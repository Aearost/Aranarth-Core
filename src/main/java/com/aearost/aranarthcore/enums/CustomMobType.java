package com.aearost.aranarthcore.enums;

import org.bukkit.entity.EntityType;

/**
 * Represents the custom mobs of Aranarth, each being a changed version of a vanilla mob.
 */
public enum CustomMobType {

    HULKING_ZOMBIE("Hulking Zombie", EntityType.ZOMBIE, 1.7, 60, 6, 3),
    BROODMOTHER("Broodmother", EntityType.SPIDER, 2, 50, 4, 3),
    ALPHA_CREEPER("Alpha Creeper", EntityType.CREEPER, 1.4, 40, 0, 3),
    ALPHA_ENDERMAN("Alpha Enderman", EntityType.ENDERMAN, 1.3, 80, 10, 3),
    ALPHA_SKELETON("Alpha Skeleton", EntityType.SKELETON, 1.25, 40, 4, 3);

    private final String displayName;
    private final EntityType baseType;
    private final double scale;
    private final double health;
    private final double attackDamage;
    private final double hunterPayMultiplier;

    CustomMobType(String displayName, EntityType baseType, double scale, double health, double attackDamage, double hunterPayMultiplier) {
        this.displayName = displayName;
        this.baseType = baseType;
        this.scale = scale;
        this.health = health;
        this.attackDamage = attackDamage;
        this.hunterPayMultiplier = hunterPayMultiplier;
    }

    public String getDisplayName() {
        return displayName;
    }

    public EntityType getBaseType() {
        return baseType;
    }

    public double getScale() {
        return scale;
    }

    public double getHealth() {
        return health;
    }

    public double getAttackDamage() {
        return attackDamage;
    }

    public double getHunterPayMultiplier() {
        return hunterPayMultiplier;
    }
}
