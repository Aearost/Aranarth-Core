package com.aearost.aranarthcore.enums;

import org.bukkit.entity.EntityType;

/**
 * Represents the custom mobs of Aranarth, each being a changed version of a vanilla mob.
 */
public enum CustomMobType {

    HULKING_ZOMBIE("Hulking Zombie", EntityType.ZOMBIE, 1.7, 100, 7.5, 3, true),
    BROODMOTHER("Broodmother", EntityType.SPIDER, 2, 80, 5, 3, true),
    ALPHA_CREEPER("Alpha Creeper", EntityType.CREEPER, 1.4, 60, 0, 3, true),
    ALPHA_ENDERMAN("Alpha Enderman", EntityType.ENDERMAN, 1.3, 120, 17.5, 3, true),
    ALPHA_SKELETON("Alpha Skeleton", EntityType.SKELETON, 1.25, 70, 5, 3, true),
    DART_FROG("Dart Frog", EntityType.FROG, 0.75, 10, 0, 1, false),
    TAPIR("Tapir", EntityType.PIG, 1.3, 10, 0, 1, false),
    TOUCAN("Toucan", EntityType.PARROT, 1.15, 6, 0, 1, false),
    MONKEY("Monkey", EntityType.FOX, 1.5, 10, 0, 1, false),
    TURTLE_DUCK("Turtle Duck", EntityType.CHICKEN, 1.2, 8, 0, 1, false),
    FLYING_BOAR("Flying Boar", EntityType.PIG, 1.35, 14, 4, 1, false);

    private final String displayName;
    private final EntityType baseType;
    private final double scale;
    private final double health;
    private final double attackDamage;
    private final double hunterPayMultiplier;
    private final boolean isMonster;

    CustomMobType(String displayName, EntityType baseType, double scale, double health, double attackDamage, double hunterPayMultiplier,
            boolean isMonster) {
        this.displayName = displayName;
        this.baseType = baseType;
        this.scale = scale;
        this.health = health;
        this.attackDamage = attackDamage;
        this.hunterPayMultiplier = hunterPayMultiplier;
        this.isMonster = isMonster;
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

    public boolean isMonster() {
        return isMonster;
    }

    /**
     * Provides whether the mob has a look of its own for its babies.
     *
     * @return True if it can be a baby.
     */
    public boolean hasBaby() {
        return this == MONKEY || this == TURTLE_DUCK || this == FLYING_BOAR;
    }
}
