package dev.nxnative.android;

import java.util.HashMap;
import java.util.Map;

/** CompatReport (the Mali Compatibility Center's facts, path, tested rows and report); prints "ok" */
public final class CompatReportJvmTest {
    static void check(boolean c, String what) { if (!c) { System.err.println("FAIL: " + what); System.exit(1); } }

    static Map<String, String> f(String... kv) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    public static void main(String[] a) {
        // parse: facts and extensions, as nxlaunch.c's vkSystemInfo writes them (the SM-A076B's system driver)
        CompatReport.SystemInfo s = CompatReport.parse("vk.instance=1.4.0\ngpu.name=Mali-G57 MC2\ngpu.vendor=0x13b5\ndriver.id=9\ndriver.info=v1.r56p0-19eac0\n"
                + "ext.count=2\nx=VK_KHR_swapchain 70\nx=VK_EXT_robustness2 1\n");
        check("Mali-G57 MC2".equals(s.get("gpu.name")), "gpu.name");
        check(s.extensions.size() == 2 && "VK_KHR_swapchain".equals(s.extensions.get(0)[0]) && "70".equals(s.extensions.get(0)[1]), "extensions in order with spec");
        check(!s.facts.containsKey("x"), "extension lines are not facts");
        check(CompatReport.parse(null).get("error").length() > 0, "no host: an error, not an empty page");

        // driver IDs and Mali
        check("Arm proprietary".equals(CompatReport.driverIdName("9")), "9 is Arm");
        check("Mesa PanVK".equals(CompatReport.driverIdName("20")), "20 is PanVK");
        check("Mesa Turnip".equals(CompatReport.driverIdName("18")), "18 is Turnip");
        check(CompatReport.driverIdName("999") == null && CompatReport.driverIdName("x") == null && CompatReport.driverIdName("0") == null, "unknown IDs");
        check("ID 999".equals(CompatReport.driverLine("999")) && "Arm proprietary (9)".equals(CompatReport.driverLine("9")), "driverLine");
        check(CompatReport.isMali("0x13B5") && !CompatReport.isMali("0x5143") && !CompatReport.isMali(null), "isMali");

        // the drawing path, as vka_dev.c: placed, else alias, else staging on Arm/PanVK, else none
        check(CompatReport.drawPath(f("driver.id", "9", "memory.placedUsable", "0", "memory.fdAlias", "0")) == CompatReport.PATH_STAGING, "SM-A076B: staging");
        check(CompatReport.drawPath(f("driver.id", "20", "memory.placedUsable", "1")) == CompatReport.PATH_PLACED, "placed first");
        check(CompatReport.drawPath(f("driver.id", "9", "memory.fdAlias", "1")) == CompatReport.PATH_ALIAS, "alias before staging");
        check(CompatReport.drawPath(f("driver.id", "8")) == CompatReport.PATH_NONE, "Qualcomm without placed maps: none");
        check(CompatReport.drawPath(f()) == CompatReport.PATH_UNKNOWN && CompatReport.drawPath(null) == CompatReport.PATH_UNKNOWN, "no facts: unknown");

        // tested: only recorded runs
        check(CompatReport.testedFor("SM-A076B").size() == 1, "the SM-A076B is tested");
        check(CompatReport.testedFor("Pixel 9").isEmpty() && CompatReport.testedFor(null).isEmpty(), "another phone is not");

        // the report: sections, the path, the tested line, every extension
        String r = CompatReport.report("Valkryie", s, "System", f("driver.id", "9"), false, "Pixel 9");
        check(r.contains("Arm proprietary (9)") && r.contains("Arm Mali"), "driver line in report");
        check(r.contains("Mali shadow/staging buffers"), "path in report");
        check(r.contains("This phone: not tested."), "untested phone in report");
        check(r.contains("== Device extensions (2) ==") && r.contains("VK_EXT_robustness2 v1"), "extensions in report");
        check(CompatReport.report("V", s, "System", f(), true, "SM-A076B").contains("This phone: Samsung SM-A076B"), "tested phone in report");
        check(CompatReport.report("V", s, "System", f("driver.id", "9"), true, "x").contains("driver picked before"), "stale noted");
        System.out.println("ok");
    }
}
