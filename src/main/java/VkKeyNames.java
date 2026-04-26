import java.util.HashMap;
import java.util.Map;

public final class VkKeyNames {

    private static final Map<Integer, String> MAP = new HashMap<>();

    static {
        MAP.put(0x08, "Backspace");
        MAP.put(0x09, "Tab");
        MAP.put(0x0C, "Clear");
        MAP.put(0x0D, "Enter");
        MAP.put(0x10, "Shift");
        MAP.put(0x11, "Ctrl");
        MAP.put(0x12, "Alt");
        MAP.put(0x13, "Pause");
        MAP.put(0x14, "Caps Lock");
        MAP.put(0x1B, "Esc");
        MAP.put(0x20, "Space");
        MAP.put(0x21, "Page Up");
        MAP.put(0x22, "Page Down");
        MAP.put(0x23, "End");
        MAP.put(0x24, "Home");
        MAP.put(0x25, "Left Arrow");
        MAP.put(0x26, "Up Arrow");
        MAP.put(0x27, "Right Arrow");
        MAP.put(0x28, "Down Arrow");
        MAP.put(0x29, "Select");
        MAP.put(0x2A, "Print");
        MAP.put(0x2B, "Execute");
        MAP.put(0x2C, "Print Screen");
        MAP.put(0x2D, "Insert");
        MAP.put(0x2E, "Delete");
        MAP.put(0x2F, "Help");

        for (int i = 0; i <= 9; i++) MAP.put(0x30 + i, String.valueOf(i));
        for (int i = 0; i < 26; i++) MAP.put(0x41 + i, String.valueOf((char) ('A' + i)));

        MAP.put(0x5B, "Left Win");
        MAP.put(0x5C, "Right Win");
        MAP.put(0x5D, "Menu");

        MAP.put(0x60, "Num 0");
        MAP.put(0x61, "Num 1");
        MAP.put(0x62, "Num 2");
        MAP.put(0x63, "Num 3");
        MAP.put(0x64, "Num 4");
        MAP.put(0x65, "Num 5");
        MAP.put(0x66, "Num 6");
        MAP.put(0x67, "Num 7");
        MAP.put(0x68, "Num 8");
        MAP.put(0x69, "Num 9");
        MAP.put(0x6A, "Num *");
        MAP.put(0x6B, "Num +");
        MAP.put(0x6C, "Num Separator");
        MAP.put(0x6D, "Num -");
        MAP.put(0x6E, "Num .");
        MAP.put(0x6F, "Num /");

        for (int i = 1; i <= 24; i++) MAP.put(0x6F + i, "F" + i);

        MAP.put(0x90, "Num Lock");
        MAP.put(0x91, "Scroll Lock");

        MAP.put(0xA0, "Left Shift");
        MAP.put(0xA1, "Right Shift");
        MAP.put(0xA2, "Left Ctrl");
        MAP.put(0xA3, "Right Ctrl");
        MAP.put(0xA4, "Left Alt");
        MAP.put(0xA5, "Right Alt");

        MAP.put(0xAD, "Volume Mute");
        MAP.put(0xAE, "Volume Down");
        MAP.put(0xAF, "Volume Up");
        MAP.put(0xB0, "Next Track");
        MAP.put(0xB1, "Prev Track");
        MAP.put(0xB2, "Stop Media");
        MAP.put(0xB3, "Play/Pause");
        MAP.put(0xB6, "Prev Track"); // duplicate code, keep anyway
        MAP.put(0xB7, "Next Track"); // duplicate code
        MAP.put(0xB8, "End"); // duplicate code

        MAP.put(0xBA, ";");
        MAP.put(0xBB, "=");
        MAP.put(0xBC, ",");
        MAP.put(0xBD, "-");
        MAP.put(0xBE, ".");
        MAP.put(0xBF, "/");
        MAP.put(0xC0, "`");
        MAP.put(0xDB, "[");
        MAP.put(0xDC, "\\");
        MAP.put(0xDD, "]");
        MAP.put(0xDE, "'");
    }

    private VkKeyNames() {}

    public static String getKeyName(int vkCode) {
        String name = MAP.get(vkCode);
        return name != null ? name : "Key(0x" + Integer.toHexString(vkCode).toUpperCase() + ")";
    }
}
