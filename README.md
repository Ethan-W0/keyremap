# Key Remapper — Windows 键盘按键映射工具

基于 Windows 低级键盘钩子 (WH_KEYBOARD_LL) 实现的按键重映射工具，可将任意按键替换为另一个按键。

## 功能

- 全局键盘钩子，拦截系统所有键盘输入
- 按键映射：按下 A 键，系统输出 S 键（或其他任意键）
- 可视化映射表管理（添加 / 删除 / 清空）
- 图形界面捕获按键（弹窗按两次按键即可完成映射配置）

## 技术栈

| 层 | 技术 | 版本 |
|---|---|---|
| 语言 | Java | 17 |
| UI 框架 | JavaFX (OpenJFX) | 21 |
| 原生调用 | JNA + jna-platform | 5.13.0 |
| 构建 | Maven | 3.x |

## 技术架构

### 整体数据流

```
用户按下键盘
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│  Windows 内核                                            │
│  原始键盘输入进入系统硬件输入队列                           │
└──────────────────────┬──────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────┐
│  WH_KEYBOARD_LL 钩子链                                   │
│  Windows 按安装顺序调用每个钩子回调                         │
│                                                         │
│  ┌──────────────────────────────────────────────────┐   │
│  │  MyCallback.callback(nCode, wParam, kbdStruct)    │   │
│  │                                                  │   │
│  │  ① nCode != 0  →  直接放行 (CallNextHookEx)       │   │
│  │  ② 捕获模式?   →  交给 captureListener, 消耗按键   │   │
│  │  ③ 注入事件?   →  injecting 标志 或                │   │
│  │                  LLKHF_INJECTED 标志 → 放行       │   │
│  │  ④ 有映射?     →  消耗原按键(return 1)             │   │
│  │                  调用 SendInput 注入目标按键        │   │
│  │  ⑤ 无映射      →  放行 (CallNextHookEx)            │   │
│  └──────────────────────────────────────────────────┘   │
│                                                         │
│  返回 1 = 消耗按键（系统不继续处理）                        │
│  返回 CallNextHookEx = 放行按键（传递给下一个钩子/系统）     │
└─────────────────────────────────────────────────────────┘
```

### JNA Win32 API 调用

项目通过 JNA (Java Native Access) 直接调用 Windows `user32.dll` 中的 API，无需编写 C/C++ 原生代码：

| Win32 API | 用途 | 调用位置 |
|---|---|---|
| `SetWindowsHookExW` | 安装 WH_KEYBOARD_LL 全局低级键盘钩子 | [KeyboardHookService.java:44](src/main/java/KeyboardHookService.java#L44) |
| `CallNextHookEx` | 将按键事件传递给钩子链中的下一个钩子（放行） | [MyCallback.java:63](src/main/java/MyCallback.java#L63) |
| `UnhookWindowsHookEx` | 卸载键盘钩子 | [KeyboardHookService.java:49](src/main/java/KeyboardHookService.java#L49) |
| `GetMessageW` | 消息泵循环，保持钩子线程存活并接收钩子回调 | [KeyboardHookService.java:46](src/main/java/KeyboardHookService.java#L46) |
| `SendInput` | 向系统输入队列注入合成按键事件 | [KeyboardHookService.java:142](src/main/java/KeyboardHookService.java#L142) |
| `PostThreadMessageW` | 向消息泵线程发送 WM_QUIT 消息以停止钩子 | [KeyboardHookService.java:58](src/main/java/KeyboardHookService.java#L58) |

### 按键映射核心逻辑

```
按下 A 键 (VK=0x41)  →  映射表查询  →  目标键 S (VK=0x53)

  原始事件: WM_KEYDOWN  vkCode=0x41 (A)
       │
       ├─ markRemappedDown(0x41)    // 记录 A 已按下，用于键抬起匹配
       ├─ doInject(0x53, true)       // 注入 S 键按下事件
       │    ├─ setInjecting(true)    // 置注入标志，防止注入的 S 被误捕获
       │    ├─ SendInput(0x53, KEYDOWN)
       │    └─ setInjecting(false)
       └─ return 1                   // 消耗 A 键按下，系统不再处理

  原始事件: WM_KEYUP    vkCode=0x41 (A)
       │
       ├─ isRemappedDown(0x41) → true  // 之前已标记按下
       ├─ unmarkRemappedDown(0x41)     // 清除标记
       ├─ doInject(0x53, false)        // 注入 S 键抬起事件
       └─ return 1                     // 消耗 A 键抬起

  注入的 S 键事件再次进入钩子:
       │
       ├─ injecting=true 或 flags 含 LLKHF_INJECTED(0x10) → 直接放行
       └─ S 键无映射 → 放行给系统 → 系统输出 "s" 字符
```

### 防注入循环机制（双重保护）

1. **`injecting` 易失标志** — `doInject()` 在调用 `SendInput` 前后设置/清除。注入事件经过同一线程时被识别并放行。
2. **`LLKHF_INJECTED` 系统标志** — Windows 自动在 `SendInput` 生成的按键事件的 `KBDLLHOOKSTRUCT.flags` 第 4 位 (0x10) 置 1。作为独立于时序的第二道防线。

### 线程模型

```
┌──────────────────────────────┐    ┌─────────────────────────────┐
│  JavaFX Application Thread   │    │  Hook Pump Thread (守护线程) │
│                              │    │                             │
│  • UI 渲染和事件处理           │    │  • SetWindowsHookExW()       │
│  • TableView 数据绑定         │    │  • GetMessageW() 消息循环     │
│  • 按钮点击 → start()/stop()  │    │  • MyCallback.callback()     │
│  • captureNextKey() 注册监听  │    │    ← Windows 在此线程调用     │
│                              │    │  • SendInput() 按键注入      │
│  updateStatus() 刷新状态栏    │    │  • UnhookWindowsHookEx()    │
│      ↑                       │    │        ↑                    │
│      │    Platform.runLater() │    │        │  映射表/状态查询    │
│      └────────────────────────┼────┼────────┘  (ConcurrentHashMap)│
└──────────────────────────────┘    └─────────────────────────────┘
```

- **Hook Pump Thread** 为守护线程，随 JVM 退出而终止。
- 映射表 `keyMappings` 和按键状态 `remappedKeysDown` 使用 `ConcurrentHashMap`，跨线程安全。
- UI 更新通过 `Platform.runLater()` 切回 JavaFX 线程。

### 键码映射表

`VkKeyNames` 维护约 90 个 Windows 虚拟键码 (VK Code) 到可读名称的映射，涵盖字母、数字、功能键、修饰键、方向键、小键盘、多媒体键等。未知键码以 `Key(0x??)` 十六进制格式显示。

## 项目结构

```
untitled/
├── pom.xml
└── src/main/java/
    ├── KeyRemapApp.java          # JavaFX GUI 主程序入口
    ├── KeyboardHookService.java  # 钩子生命周期管理 + 按键映射 + SendInput 注入
    ├── MyCallback.java           # WH_KEYBOARD_LL 回调实现（核心拦截逻辑）
    └── VkKeyNames.java           # 虚拟键码 → 可读名称 映射表
```

## 构建与运行

```bash
# 编译并运行
mvn clean javafx:run

# 仅编译
mvn clean compile
```

> **注意**: 确保 `JAVA_HOME` 指向 JDK 17+，且与 `pom.xml` 中 `maven.compiler.target` 版本一致。

## 注意事项

- 必须以 Windows 用户态运行，无需管理员权限。
- `WH_KEYBOARD_LL` 是全局钩子，会拦截系统所有键盘输入。
- `SendInput` 受 UIPI (用户界面特权隔离) 限制，注入目标进程的完整性级别不能高于本进程。
