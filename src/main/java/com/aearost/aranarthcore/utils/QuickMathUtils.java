package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.objects.ChatGameRound;

import java.util.Random;

/**
 * Handles the Quick Maths chat game, where players solve a small arithmetic problem.
 */
public class QuickMathUtils {

    private static final Random random = new Random();

    private QuickMathUtils() {
    }

    /**
     * Creates a Quick Maths round with a small sum, difference, product or two-step problem.
     *
     * @return The round.
     */
    public static ChatGameRound createRound() {
        int form = random.nextInt(5);
        String problem;
        int answer;
        switch (form) {
            case 0 -> {
                int a = 10 + random.nextInt(90);
                int b = 10 + random.nextInt(90);
                problem = a + " + " + b;
                answer = a + b;
            }
            case 1 -> {
                int a = 30 + random.nextInt(70);
                int b = 10 + random.nextInt(a - 10);
                problem = a + " - " + b;
                answer = a - b;
            }
            case 2 -> {
                int a = 3 + random.nextInt(10);
                int b = 3 + random.nextInt(13);
                problem = a + " x " + b;
                answer = a * b;
            }
            case 3 -> {
                int a = 2 + random.nextInt(8);
                int b = 2 + random.nextInt(8);
                int c = 2 + random.nextInt(19);
                problem = a + " x " + b + " + " + c;
                answer = a * b + c;
            }
            default -> {
                // Multiplication comes first, so this one catches players who work left to right
                int a = 2 + random.nextInt(19);
                int b = 2 + random.nextInt(8);
                int c = 2 + random.nextInt(8);
                problem = a + " + " + b + " x " + c;
                answer = a + b * c;
            }
        }
        return new ChatGameRound(ChatGameType.QUICK_MATH, problem, String.valueOf(answer));
    }

    /**
     * Determines whether a chat message is the answer to the problem, ignoring spacing.
     *
     * @param answer The answer to the problem.
     * @param message The chat message.
     * @return True if the message is the answer.
     */
    public static boolean isCorrectAnswer(String answer, String message) {
        return message.replaceAll("\\s+", "").equals(answer);
    }
}
