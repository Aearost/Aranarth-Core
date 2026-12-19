package com.aearost.aranarthcore.enums;

import java.util.Locale;

/**
 * Represents the actions that Simon Says can ask players to do. {@code FREEZE} is the "STOP!!!" round, where every
 * active player who stays still is rewarded instead of the first to act.
 */
public enum SimonSaysTask {
    JUMP(3),
    SNEAK(5),
    FISH(1),
    EAT(1),
    BREAK(5),
    PLACE(3),
    SWING(10),
    LOOK_UP(1),
    LOOK_DOWN(1),
    DROP(1),
    FREEZE(0);

    /** How many times the action must be done to complete the task. */
    private final int requiredCount;

    SimonSaysTask(int requiredCount) {
        this.requiredCount = requiredCount;
    }

    /**
     * Provides the task with the given name, ignoring case.
     *
     * @param name The name of the task, such as {@code look_up}.
     * @return The task, or null if no task has that name.
     */
    public static SimonSaysTask fromName(String name) {
        for (SimonSaysTask task : values()) {
            if (task.name().equalsIgnoreCase(name)) {
                return task;
            }
        }
        return null;
    }

    /**
     * Provides the lang key of the instruction that Simon gives for this task.
     *
     * @return The lang key, such as {@code chatgame.simon_task_jump}.
     */
    public String getLangKey() {
        return "chatgame.simon_task_" + name().toLowerCase(Locale.ROOT);
    }

    public int getRequiredCount() {
        return requiredCount;
    }
}
