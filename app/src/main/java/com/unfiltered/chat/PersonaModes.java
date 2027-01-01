package com.unfiltered.chat;

import java.util.Locale;

/**
 * v1.1.0 reply modes: Grounded, Imaginative and Think.
 * The mode is added to the system prompt of every request (typed, voice, local and cloud).
 * Imaginative mode tells the model to mark every speculative idea with [Speculation] and to
 * keep speculation apart from verified facts.
 */
public final class PersonaModes {
    private PersonaModes() {}

    public enum Mode {
        GROUNDED("Grounded"),
        IMAGINATIVE("Imaginative"),
        THINK("Think");

        public final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    public static final Mode DEFAULT = Mode.GROUNDED;
    public static final String SPECULATION_MARK = "[Speculation]";
    public static final String PREF_KEY = "personaMode";

    public static Mode parse(String saved) {
        if (saved == null) return DEFAULT;
        String s = saved.trim().toLowerCase(Locale.US);
        if (s.equals("imaginative")) return Mode.IMAGINATIVE;
        if (s.equals("think")) return Mode.THINK;
        return DEFAULT;
    }

    /** Grounded -> Imaginative -> Think -> Grounded. */
    public static Mode next(Mode current) {
        Mode m = current == null ? DEFAULT : current;
        if (m == Mode.GROUNDED) return Mode.IMAGINATIVE;
        if (m == Mode.IMAGINATIVE) return Mode.THINK;
        return Mode.GROUNDED;
    }

    public static String prompt(Mode mode) {
        Mode m = mode == null ? DEFAULT : mode;
        if (m == Mode.IMAGINATIVE) {
            return "Answer mode: Imaginative. Explore bold ideas, stories and speculation. "
                    + "Prefix every speculative or unverified idea with " + SPECULATION_MARK
                    + " and never present speculation as a verified fact. Keep verified facts separate from speculation.";
        }
        if (m == Mode.THINK) {
            return "Answer mode: Think. Work through the problem step by step before the final answer. "
                    + "Show the short reasoning steps, then give the answer.";
        }
        return "Answer mode: Grounded. Stay with verified facts. Clearly separate what is known from what is not known, "
                + "and say plainly when something is unverified.";
    }

    public static String explain(Mode mode) {
        Mode m = mode == null ? DEFAULT : mode;
        if (m == Mode.IMAGINATIVE) return "Imaginative: bold ideas and speculation, marked " + SPECULATION_MARK + ".";
        if (m == Mode.THINK) return "Think: short step by step reasoning, then the answer.";
        return "Grounded: verified facts, no speculation.";
    }

    public static boolean marksSpeculation(Mode mode) {
        return (mode == null ? DEFAULT : mode) == Mode.IMAGINATIVE;
    }
}
