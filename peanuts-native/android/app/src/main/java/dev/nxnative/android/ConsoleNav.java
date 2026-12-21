package dev.nxnative.android;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * VALKRYIE: Console Home's rules (ConsoleHomeActivity) as plain Java: the order of the games in its row, and what each controller or keyboard key does. Android's
 * KeyEvent codes as numbers, so the JVM test (ConsoleNavJvmTest) needs no Android classes.
 */
final class ConsoleNav {
    private ConsoleNav() {}

    /** One game in the row: its title ID, name, when Play last started it (ms, 0 never) and whether it is a favourite */
    static final class Item {
        final String titleId, name;
        final long used;
        final boolean favourite;
        Item(String titleId, String name, long used, boolean favourite) { this.titleId = titleId; this.name = name; this.used = used; this.favourite = favourite; }
    }

    /** Favourites first, then the most recently played, then the rest A to Z: the game the player last played is the first one a favourite does not come before */
    static final Comparator<Item> ORDER = Comparator.<Item, Boolean>comparing(i -> !i.favourite).thenComparing(i -> -i.used)
            .thenComparing(i -> i.name == null ? "" : i.name.toLowerCase(Locale.ROOT));

    static List<Item> ordered(List<Item> items) {
        List<Item> out = new ArrayList<>(items);
        out.sort(ORDER);
        return out;
    }

    static final int NONE = 0, LEFT = 1, RIGHT = 2, PLAY = 3, PAGE = 4, FAVOURITE = 5, EXIT = 6, SETTINGS = 7, FIRST = 8, LAST = 9, FILTER = 10;

    // android.view.KeyEvent
    static final int KEYCODE_BACK = 4, KEYCODE_DPAD_LEFT = 21, KEYCODE_DPAD_RIGHT = 22, KEYCODE_DPAD_CENTER = 23, KEYCODE_ENTER = 66, KEYCODE_BUTTON_A = 96,
            KEYCODE_BUTTON_B = 97, KEYCODE_BUTTON_X = 99, KEYCODE_BUTTON_Y = 100, KEYCODE_BUTTON_L1 = 102, KEYCODE_BUTTON_R1 = 103, KEYCODE_BUTTON_START = 108, KEYCODE_BUTTON_SELECT = 109,
            KEYCODE_ESCAPE = 111, KEYCODE_MOVE_HOME = 122, KEYCODE_MOVE_END = 123;

    /** What a key does: the D-pad (or a stick's D-pad keys) moves, A or Enter plays, X opens the game's page, Y marks a favourite, B or Back leaves, Start opens Settings, Select shows all games or the favourites only, L and R jump to the ends */
    static int action(int keyCode) {
        switch (keyCode) {
            case KEYCODE_DPAD_LEFT: return LEFT;
            case KEYCODE_DPAD_RIGHT: return RIGHT;
            case KEYCODE_BUTTON_A: case KEYCODE_DPAD_CENTER: case KEYCODE_ENTER: return PLAY;
            case KEYCODE_BUTTON_X: return PAGE;
            case KEYCODE_BUTTON_Y: return FAVOURITE;
            case KEYCODE_BUTTON_B: case KEYCODE_BACK: case KEYCODE_ESCAPE: return EXIT;
            case KEYCODE_BUTTON_START: return SETTINGS;
            case KEYCODE_BUTTON_SELECT: return FILTER;
            case KEYCODE_BUTTON_L1: case KEYCODE_MOVE_HOME: return FIRST;
            case KEYCODE_BUTTON_R1: case KEYCODE_MOVE_END: return LAST;
            default: return NONE;
        }
    }

    /** The row with the favourites-only filter on: the favourites in the row's order; the whole row when none is a favourite (an empty row would hide every game) */
    static List<Item> filtered(List<Item> ordered, boolean favouritesOnly) {
        if (!favouritesOnly) return ordered;
        List<Item> out = new ArrayList<>();
        for (Item i : ordered) if (i.favourite) out.add(i);
        return out.isEmpty() ? ordered : out;
    }

    /** The selection after a move, kept in the row (no wrap: the ends stay the ends); -1 for an empty row */
    static int move(int at, int action, int count) {
        if (count <= 0) return -1;
        int i = Math.max(0, Math.min(count - 1, at));
        switch (action) {
            case LEFT: return Math.max(0, i - 1);
            case RIGHT: return Math.min(count - 1, i + 1);
            case FIRST: return 0;
            case LAST: return count - 1;
            default: return i;
        }
    }
}
