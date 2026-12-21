package dev.peanuts.overlay;

/**
 * VALKRYIE: the overlay's heat line from Android's own thermal status (PowerManager.getCurrentThermalStatus, API 29), for phones whose thermal zones the app
 * cannot read (SocZones finds none: on the SM-A076B every /sys/class/thermal zone is denied, while the thermal HAL answers through PowerManager). The status is
 * the system's own reading of the phone's heat, not a temperature: the row names it as a word ("Moderate"), never as degrees. Read only, nothing is set.
 * Pure Java (the PowerManager.THERMAL_STATUS_* values as numbers): checked on the JVM (ThermalStatusJvmTest).
 */
public final class ThermalStatus {
    private ThermalStatus() {}

    /** PowerManager.THERMAL_STATUS_NONE .. THERMAL_STATUS_SHUTDOWN */
    static final int NONE = 0, LIGHT = 1, MODERATE = 2, SEVERE = 3, CRITICAL = 4, EMERGENCY = 5, SHUTDOWN = 6;
    private static final String[] WORDS = {"None", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown"};

    /** The status as the overlay shows it; null for one Android does not define (no reading: -1, or a value from a later Android) */
    static String word(int status) {
        return status >= NONE && status < WORDS.length ? WORDS[status] : null;
    }

    /**
     * The row's colour level, as the other rows': 0 plain, 1 yellow, 2 red. MODERATE is yellow and SEVERE or worse red: Android documents MODERATE as
     * "moderate throttling where UX is not largely impacted" and SEVERE as "severe throttling where UX is largely impacted" (the system throttles; the app
     * changes nothing either way)
     */
    static int level(int status) {
        return status >= SEVERE ? 2 : status == MODERATE ? 1 : 0;
    }

    /**
     * Whether the table shows the row: always when the phone gives no temperature (zoneRead false) and the status reads, so heat is never left out; beside a
     * temperature only from LIGHT up, where it adds something. Without the item switched on, only from SEVERE up, as the pill shows its warnings
     */
    static boolean shown(int status, boolean zoneRead, boolean item) {
        if (word(status) == null) return false;
        if (!item) return status >= SEVERE;
        return !zoneRead || status >= LIGHT;
    }
}
