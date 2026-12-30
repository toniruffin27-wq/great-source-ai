package com.unfiltered.chat;

import java.util.Locale;

/** Pure Cloud / Local / Auto route rules for the composer switch. Cloud is the safe default. */
public final class ModelRouter {
    private ModelRouter() {}

    public enum Mode {
        CLOUD("Cloud"), LOCAL("Local"), AUTO("Auto");
        public final String label;
        Mode(String label) { this.label = label; }
    }

    public static final Mode DEFAULT = Mode.CLOUD;

    public static Mode parse(String saved) {
        if (saved == null) return DEFAULT;
        String s = saved.trim().toLowerCase(Locale.US);
        if (s.equals("local")) return Mode.LOCAL;
        if (s.equals("auto")) return Mode.AUTO;
        return DEFAULT;
    }

    /** Cloud -> Local (when installed) -> Auto -> Cloud. Local is skipped when no model is installed. */
    public static Mode next(Mode current, boolean localAvailable) {
        Mode m = current == null ? DEFAULT : current;
        if (m == Mode.CLOUD) return localAvailable ? Mode.LOCAL : Mode.AUTO;
        if (m == Mode.LOCAL) return Mode.AUTO;
        return Mode.CLOUD;
    }

    /** The model the route should select. Cloud never selects a local model; Local never selects a cloud model. */
    public static String chooseModel(Mode mode, String cloudModel, String localModel, boolean localAvailable) {
        Mode m = mode == null ? DEFAULT : mode;
        if (m == Mode.LOCAL) return localAvailable ? localModel : null;
        return cloudModel == null || cloudModel.trim().isEmpty() ? null : cloudModel.trim();
    }

    public static boolean sendsToCloud(Mode mode) { return mode != Mode.LOCAL; }

    public static String explain(Mode mode) {
        Mode m = mode == null ? DEFAULT : mode;
        if (m == Mode.LOCAL) return "Local model only. Prompts stay on this tablet.";
        if (m == Mode.AUTO) return "Auto: Source Cloud first, with fallback when needed.";
        return "Cloud through the Source Cloud AI Bridge.";
    }
}
