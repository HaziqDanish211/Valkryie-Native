package dev.nxnative.android;

import java.util.Arrays;
import java.util.List;

/** ConsoleNav (Console mode's row order and keys); prints "ok" */
public final class ConsoleNavJvmTest {
    static void check(boolean c, String what) { if (!c) { System.err.println("FAIL: " + what); System.exit(1); } }

    public static void main(String[] a) {
        // order: favourites first, then the last played, then A to Z
        List<ConsoleNav.Item> o = ConsoleNav.ordered(Arrays.asList(
                new ConsoleNav.Item("A", "Zelda", 0, false),
                new ConsoleNav.Item("B", "FC 27", 500, false),
                new ConsoleNav.Item("C", "Mario", 100, true),
                new ConsoleNav.Item("D", "animal", 0, false),
                new ConsoleNav.Item("E", "Kirby", 900, false)));
        StringBuilder s = new StringBuilder();
        for (ConsoleNav.Item i : o) s.append(i.titleId);
        check(s.toString().equals("CEBDA"), "order: " + s);

        // keys
        check(ConsoleNav.action(96) == ConsoleNav.PLAY && ConsoleNav.action(23) == ConsoleNav.PLAY && ConsoleNav.action(66) == ConsoleNav.PLAY, "A, centre, Enter play");
        check(ConsoleNav.action(97) == ConsoleNav.EXIT && ConsoleNav.action(4) == ConsoleNav.EXIT && ConsoleNav.action(111) == ConsoleNav.EXIT, "B, Back, Escape leave");
        check(ConsoleNav.action(99) == ConsoleNav.PAGE && ConsoleNav.action(100) == ConsoleNav.FAVOURITE && ConsoleNav.action(108) == ConsoleNav.SETTINGS, "X, Y, Start");
        check(ConsoleNav.action(21) == ConsoleNav.LEFT && ConsoleNav.action(22) == ConsoleNav.RIGHT, "D-pad");
        check(ConsoleNav.action(102) == ConsoleNav.FIRST && ConsoleNav.action(103) == ConsoleNav.LAST, "L and R");
        check(ConsoleNav.action(29) == ConsoleNav.NONE, "a letter does nothing");
        check(ConsoleNav.action(109) == ConsoleNav.FILTER, "Select filters");

        // the favourites filter: favourites only, in order; the whole row when there is none
        check(ConsoleNav.filtered(o, true).size() == 1 && "C".equals(ConsoleNav.filtered(o, true).get(0).titleId), "favourites only");
        check(ConsoleNav.filtered(o, false).size() == 5, "filter off: all");
        List<ConsoleNav.Item> none = Arrays.asList(new ConsoleNav.Item("A", "Zelda", 0, false));
        check(ConsoleNav.filtered(none, true).size() == 1, "no favourite: all, not an empty row");

        // moves: no wrap, clamped, empty
        check(ConsoleNav.move(0, ConsoleNav.LEFT, 5) == 0 && ConsoleNav.move(4, ConsoleNav.RIGHT, 5) == 4, "the ends stay");
        check(ConsoleNav.move(2, ConsoleNav.RIGHT, 5) == 3 && ConsoleNav.move(2, ConsoleNav.LEFT, 5) == 1, "one step");
        check(ConsoleNav.move(2, ConsoleNav.FIRST, 5) == 0 && ConsoleNav.move(2, ConsoleNav.LAST, 5) == 4, "jumps");
        check(ConsoleNav.move(9, ConsoleNav.PLAY, 3) == 2, "an old index is clamped");
        check(ConsoleNav.move(0, ConsoleNav.RIGHT, 0) == -1, "empty row");
        System.out.println("ok");
    }
}
