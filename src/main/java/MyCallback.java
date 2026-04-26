import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;

import java.util.function.Consumer;

public class MyCallback implements WinUser.LowLevelKeyboardProc {

    private final KeyboardHookService service;

    public MyCallback(KeyboardHookService service) {
        this.service = service;
    }

    @Override
    public WinDef.LRESULT callback(int nCode, WinDef.WPARAM wParam, WinUser.KBDLLHOOKSTRUCT kbdStruct) {
        if (nCode != 0) {
            return chain(nCode, wParam, kbdStruct);
        }

        int vkCode = kbdStruct.vkCode;
        int msg = wParam.intValue();
        boolean isKeyDown = (msg == WinUser.WM_KEYDOWN || msg == WinUser.WM_SYSKEYDOWN);
        boolean isKeyUp = (msg == WinUser.WM_KEYUP || msg == WinUser.WM_SYSKEYUP);

        Consumer<Integer> captureListener = service.getCaptureListener();
        if (captureListener != null && isKeyDown) {
            service.clearCaptureListener();
            captureListener.accept(vkCode);
            return new WinDef.LRESULT(1);
        }

        if (service.isInjecting() || (kbdStruct.flags & 0x10) != 0) {
            return chain(nCode, wParam, kbdStruct);
        }

        Integer target = service.getMappingTarget(vkCode);
        if (target != null) {
            if (isKeyDown) {
                service.markRemappedDown(vkCode);
                doInject(target, true);
                return new WinDef.LRESULT(1);
            } else if (isKeyUp && service.isRemappedDown(vkCode)) {
                service.unmarkRemappedDown(vkCode);
                doInject(target, false);
                return new WinDef.LRESULT(1);
            }
        }

        return chain(nCode, wParam, kbdStruct);
    }

    private void doInject(int vkCode, boolean isKeyDown) {
        service.setInjecting(true);
        try {
            service.injectKey(vkCode, isKeyDown);
        } finally {
            service.setInjecting(false);
        }
    }

    private WinDef.LRESULT chain(int nCode, WinDef.WPARAM wParam, WinUser.KBDLLHOOKSTRUCT kbdStruct) {
        return KeyboardHookService.User32.INSTANCE.CallNextHookEx(
                null, nCode, wParam,
                new WinDef.LPARAM(Pointer.nativeValue(kbdStruct.getPointer())));
    }
}
