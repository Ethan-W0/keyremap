import com.sun.jna.Library;
import com.sun.jna.Native;

import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class KeyboardHookService {

    public interface User32 extends Library {
        User32 INSTANCE = Native.load("user32", User32.class);

        WinUser.HHOOK SetWindowsHookExW(int idHook, WinUser.HOOKPROC lpfn, WinDef.HINSTANCE hMod, int dwThreadId);
        WinDef.LRESULT CallNextHookEx(WinUser.HHOOK hhk, int nCode, WinDef.WPARAM wParam, WinDef.LPARAM lParam);
        boolean UnhookWindowsHookEx(WinUser.HHOOK hhk);
        int GetMessageW(WinUser.MSG lpMsg, WinDef.HWND hWnd, int wMsgFilterMin, int wMsgFilterMax);
        WinDef.DWORD SendInput(WinDef.DWORD nInputs, WinUser.INPUT[] pInputs, int cbSize);
        boolean PostThreadMessageW(int idThread, int Msg, WinDef.WPARAM wParam, WinDef.LPARAM lParam);
    }

    private static final int WM_QUIT = 0x0012;

    private final Map<Integer, Integer> keyMappings = new ConcurrentHashMap<>();
    private final Set<Integer> remappedKeysDown = ConcurrentHashMap.newKeySet();
    private volatile Consumer<Integer> captureListener;
    private volatile boolean injecting;

    private Thread pumpThread;
    private volatile boolean running;
    private WinUser.HHOOK hookHandle;
    private int pumpThreadId;

    public void start() {
        if (running) return;
        running = true;
        pumpThread = new Thread(() -> {
            pumpThreadId = Kernel32.INSTANCE.GetCurrentThreadId();
            MyCallback callback = new MyCallback(this);
            hookHandle = User32.INSTANCE.SetWindowsHookExW(WinUser.WH_KEYBOARD_LL, callback, null, 0);
            WinUser.MSG msg = new WinUser.MSG();
            while (running && User32.INSTANCE.GetMessageW(msg, null, 0, 0) != 0) {
                // message pump — callback fires on this thread
            }
            User32.INSTANCE.UnhookWindowsHookEx(hookHandle);
        });
        pumpThread.setDaemon(true);
        pumpThread.start();
    }

    public void stop() {
        running = false;
        if (pumpThreadId != 0) {
            User32.INSTANCE.PostThreadMessageW(pumpThreadId, WM_QUIT, null, null);
        }
        if (pumpThread != null) {
            try {
                pumpThread.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        pumpThreadId = 0;
    }

    public boolean isRunning() {
        return running;
    }

    public void addMapping(int fromVk, int toVk) {
        keyMappings.put(fromVk, toVk);
    }

    public void removeMapping(int fromVk) {
        keyMappings.remove(fromVk);
        remappedKeysDown.remove(fromVk);
    }

    public Map<Integer, Integer> getMappings() {
        return new ConcurrentHashMap<>(keyMappings);
    }

    public void clearMappings() {
        keyMappings.clear();
        remappedKeysDown.clear();
    }

    public void captureNextKey(Consumer<Integer> listener) {
        this.captureListener = listener;
    }

    public void cancelCapture() {
        this.captureListener = null;
    }

    // --- package-private, called by MyCallback ---

    Consumer<Integer> getCaptureListener() {
        return captureListener;
    }

    void clearCaptureListener() {
        captureListener = null;
    }

    Integer getMappingTarget(int vkCode) {
        return keyMappings.get(vkCode);
    }

    boolean isRemappedDown(int vkCode) {
        return remappedKeysDown.contains(vkCode);
    }

    void markRemappedDown(int vkCode) {
        remappedKeysDown.add(vkCode);
    }

    void unmarkRemappedDown(int vkCode) {
        remappedKeysDown.remove(vkCode);
    }

    boolean isInjecting() {
        return injecting;
    }

    void setInjecting(boolean injecting) {
        this.injecting = injecting;
    }

    // --- public SendInput wrapper ---

    public void injectKey(int vkCode, boolean isKeyDown) {
        WinUser.INPUT input = new WinUser.INPUT();
        input.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        input.input.setType("ki");
        input.input.ki.wVk = new WinDef.WORD(vkCode);
        input.input.ki.dwFlags = new WinDef.DWORD(isKeyDown ? 0 : 0x0002 /* KEYEVENTF_KEYUP */);
        User32.INSTANCE.SendInput(new WinDef.DWORD(1), new WinUser.INPUT[]{input}, input.size());
    }
}
