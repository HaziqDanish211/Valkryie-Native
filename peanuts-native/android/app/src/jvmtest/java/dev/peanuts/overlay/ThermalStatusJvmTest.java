package dev.peanuts.overlay;

/** ThermalStatus (the overlay's heat row from Android's thermal status: its word, colour and when it shows); prints "ok" */
public final class ThermalStatusJvmTest {
    static void check(boolean c, String what) { if (!c) { System.err.println("FAIL: " + what); System.exit(1); } }

    public static void main(String[] a) {
        // the words of PowerManager.THERMAL_STATUS_NONE (0) .. SHUTDOWN (6); none for no reading or an unknown value
        String[] want = {"None", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown"};
        for (int i = 0; i < want.length; i++) check(want[i].equals(ThermalStatus.word(i)), "word " + i + ": " + ThermalStatus.word(i));
        check(ThermalStatus.word(-1) == null, "-1 is no reading");
        check(ThermalStatus.word(7) == null, "7 is not defined");

        // colour: plain up to LIGHT, yellow at MODERATE, red from SEVERE
        check(ThermalStatus.level(-1) == 0 && ThermalStatus.level(0) == 0 && ThermalStatus.level(1) == 0, "plain up to LIGHT");
        check(ThermalStatus.level(2) == 1, "MODERATE is yellow");
        for (int i = 3; i <= 6; i++) check(ThermalStatus.level(i) == 2, "red at " + i);

        // shown: no temperature (the SM-A076B) -> always when it reads; beside a temperature from LIGHT; item off -> from SEVERE only
        check(ThermalStatus.shown(0, false, true), "no zone, NONE: shown");
        check(ThermalStatus.shown(2, false, true), "no zone, MODERATE: shown");
        check(!ThermalStatus.shown(-1, false, true), "no reading: not shown");
        check(!ThermalStatus.shown(0, true, true), "zone reads, NONE: not shown");
        check(ThermalStatus.shown(1, true, true), "zone reads, LIGHT: shown");
        check(!ThermalStatus.shown(2, false, false), "item off, MODERATE: not shown");
        check(ThermalStatus.shown(3, true, false), "item off, SEVERE: shown");
        check(!ThermalStatus.shown(-1, false, false), "item off, no reading: not shown");
        System.out.println("ok");
    }
}
