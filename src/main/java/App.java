import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.platform.win32.WinDef;

public class App {
    public interface User32 extends Library {
        User32 INSTANCE = Native.load("user32", User32.class);
        WinUser.HHOOK SetWindowsHookExW(int idHook,
                                       WinUser.HOOKPROC lpfn,
                                       WinDef.HINSTANCE hMod,
                                       int dwThreadId);
        WinDef.LRESULT CallNextHookEx(WinUser.HHOOK hhk,
                                      int nCode,
                                      WinDef.WPARAM wParam,
                                      WinDef.LPARAM lParam);
        boolean UnhookWindowsHookEx(WinUser.HHOOK hhk);
        int GetMessageW(WinUser.MSG lpMsg, WinDef.HWND hWnd, int wMsgFilterMin, int wMsgFilterMax);
        WinDef.DWORD SendInput(WinDef.DWORD nInputs,
                               WinUser.INPUT[] pInputs,
                               int cbSize);
    }

    public static void main(String[] args) {
        KeyboardHookService service = new KeyboardHookService();
        MyCallback myCallback = new MyCallback(service);
        WinUser.HHOOK hhook = User32.INSTANCE.SetWindowsHookExW(WinUser.WH_KEYBOARD_LL, myCallback, null, 0);
        WinUser.MSG msg = new WinUser.MSG();
        while (User32.INSTANCE.GetMessageW(msg, null, 0, 0) != 0) {
            // message pump
        }
        User32.INSTANCE.UnhookWindowsHookEx(hhook);
        System.out.println(User32.INSTANCE);
    }
}
