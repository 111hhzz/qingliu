# 清流串口 · 离线蓝牙串口 App（原生 Android + 原型与文档）

> 依据 `D:\huang\Codex\2026-12-26\app\outputs\蓝牙串口功能清单.md` 交付：**调研补充 + 技术选型 + 详细设计 + 14 页可交互 HTML 原型 + 挑选画板 + 原生 Android App（v1.0.0 调试构建）**。  
> **原生 App 已落地、通过构建并完成真机走查**：`dist/qingliu-serial-1.0.0-debug.apk`（14 MB，Debug 签名，SHA-256 `8D6786CF56C01020571D04ED20D4C2BCC0756B2C3CB5ABEA5709683DD82EC6ED`；2026-12-30 按真机反馈完成全页面返工对齐 HTML 原型：设置页改为图标行 + 底部选择面板，并重做协议工具、扫描、连接确认、终端、快捷命令/编辑、自动任务、记录/会话详情、设备档案与首页）。已在真机（`DVD_AN00`，Android 16，1224×2700，字体缩放 1.3）逐页验证页面、选择面板、权限引导、SAF 导入导出与连接失败路径，并修复高字号下的截断/换行问题；**真实蓝牙串口收发因现场无硬件尚未验证**；采用合理默认决策，详见 `docs/05-原生实现说明.md`。

---

## 立即体验

- **推荐**：直接打开 `prototype/index.html`（挑选画板：14 个页面实时预览 + 29 个关键状态截图 + 放大窗口 + 采用 / 待定 / 不要 + 备注 + 导出 JSON）。
- 或者起本地服务（对 localStorage / 剪贴板支持更稳）：

```powershell
cd D:\software\AI\114514
python -m http.server 8765 --bind 127.0.0.1
# 浏览器打开 http://127.0.0.1:8765/prototype/index.html
```

- 单页示例：`prototype/pages/04-terminal.html`、`05-commands.html`、`08-protocol-tools.html`、`10-session-detail.html` …（共 14 页，清单见 `docs/03`）。
- **UI 已按 12 条设计规范改版（v2，2026-12-29）**：标题去小标签、布局表意、图标化、单焦点、标签收敛、单层容器、卡片不等大、呼应串口产品、去浮影、无 emoji、收紧圆角、间距分级；全部页面已重新截图与回归（见 `docs/04` 第 13 节）。

---

## 交付物

| 路径 | 内容 |
|---|---|
| `dist/qingliu-serial-1.0.0-debug.apk` | 可直接安装的调试版 APK（applicationId `com.qingliu.serial`，minSdk 26 / targetSdk 35，无 INTERNET 权限） |
| `app/`、`core/` | 原生 Android 工程（Kotlin + Compose + MIUIX 0.9.4；模块 `:app` / `:core:model` / `:core:protocol` / `:core:data` / `:core:transport`） |
| `docs/05-原生实现说明.md` | 原生实现范围、14 页对照、默认决策、与设计的差异、已验证项与未验证项 |
| `docs/01-调研补充与技术选型.md` | 权限与系统版本、SPP / BLE 工程差异、帧边界与响应判定、校验与 Modbus 约定（含已验算示例帧）、安全冲突处理、MIUIX 版本与许可核实（0.9.4 / Apache-2.0 依 POM，实现前复核 GitHub LICENSE）、技术选型与风险 |
| `docs/02-架构与详细设计.md` | 五模块架构、`BluetoothTransport` 接口、SPP / BLE 实现要点、编解码 / FrameBuilder / Modbus / 帧结束判定、Room 表与 DataStore、导出 schema（field-session/v1 等）、安全策略、设计 token 与 MIUIX 映射、离线验证清单、阶段 0–4 计划 |
| `docs/03-页面清单与需求追踪.md` | 14 页逐页说明、对功能清单逐条追踪矩阵（✅ 原型覆盖 / ◐ 部分 / ○ 仅设计）、待确认决策 D-01 ~ D-14、原型已知限制 |
| `docs/04-原型使用与验证记录.md` | 打开方式、页面状态 URL 表、画板用法、50 张截图渲染结果（含 03 BLE 态）、24 项交互冒烟测试 + 10 项画板测试记录、修复记录、复现命令 |
| `prototype/index.html` | 挑选画板（自包含，无外部依赖） |
| `prototype/pages/00…13-*.html` | 14 个页面（共享 `prototype/assets/proto.css` 与 `proto.js`） |
| `screenshots/` | 原型与真机走查截图（共 126 张）已在提交 GitHub 前清理，不纳入仓库 |
| `tools/` | CDP 截图脚本、测试脚本、CRC 验算脚本与截图清单 |

---

## 技术栈（已确定，细节见 01 / 02 文档）

- **语言 / UI**：Kotlin + Jetpack Compose（Compose Multiplatform Foundation 1.12.0 对齐）+ **MIUIX** `top.yukonga.miuix.kmp:miuix-ui:0.9.4`（Maven Central 最新非预发布版；POM 声明 Apache-2.0，实现前复核 GitHub LICENSE）。
- **架构**：`:app` / `:core:model` / `:core:protocol` / `:core:data` / `:core:transport`；单 Activity + Navigation Compose；ViewModel + StateFlow + Coroutines；Room + DataStore + kotlinx.serialization。
- **传输**：自研统一 `BluetoothTransport`——SPP（RFCOMM，默认 UUID `00001101-0000-1000-8000-00805F9B34FB`，可自定义）与 BLE UART（默认 NUS，可自定义 Service / RX / TX；With / Without Response；MTU 分包）。
- **协议**：文本 / HEX（UTF-8 / ASCII / GBK、换行、帧头帧尾、CRC16-Modbus / CRC8-ATM / XOR / 累加和、大小端）、Modbus RTU 主站 03 / 04 / 06 / 10、原始字节透传。
- **零联网 / 最小权限**：不引入任何网络、广告、统计、崩溃 SDK；不申请 `INTERNET`；不申请存储权限（SAF / 系统分享导出）；关闭云备份；详见 02 文档第 8 节验证清单。

---

## 验证摘要

- 渲染：14 主页面 + 1 张 03 BLE 态 + 29 状态 + 6 画板 = **50 张截图**，逐张检查诊断均为 **0 横向溢出、0 JS 异常**。
- 交互：`python tools\smoke_test.py` → **24 / 24 通过**（预览发送、高风险按住 1.5 秒、急停按住、输入校验、清屏留痕、历史回填、防连点冷却、HEX 大小写、CRC 实时计算、导出格式切换、picker 回写等）。
- 画板：`python tools\board_test.py` → **10 / 10 通过**（标记、备注、状态切换、筛选、放大窗口同步、Esc、刷新持久化、截图墙、重置）。
- 原生 App：`:core:protocol:test` **6 / 6 通过**；`:app:assembleDebug` **BUILD SUCCESSFUL**；`:app:lintDebug` **0 errors / 14 warnings / 9 hints**；`aapt2 dump permissions` 确认**无 INTERNET 权限**。2026-12-30 完成全页面返工并重新构建 APK（SHA-256 `8D6786CF56C01020571D04ED20D4C2BCC0756B2C3CB5ABEA5709683DD82EC6ED`）：设置/档案/编辑页所有可选项改为底部选择面板，补齐协议工具、扫描、连接确认、终端、记录/会话详情、自动任务（循环/顺序、等待响应/超时重试/连续失败暂停，配置持久化）、快捷命令（设备切换、分组筛选、字节预览、导入导出、按住确认）等原型交互。**真机走查**（`A7GUUT5813000998` / `DVD_AN00`，Android 16，1224×2700，`font_scale=1.3`，走查截图已清理）已验证：首次启动权限引导与授权、空库启动、首页/设置选择面板（切换+持久化）、扫描与高级过滤、连接确认页、SPP 连接超时失败路径与终端、快捷命令增删/预览/高风险按住面板、JSON 导入导出（SAF）、自动任务配置与步骤编辑、协议工具（CRC16-Modbus 与 Modbus 请求）、记录/隐私/设备档案页、深色主题；并修复按钮文案截断、状态卡/副标题/设置行/任务徽标/高风险提示等高字号换行问题。**未验证**：真实蓝牙串口模块连接成功后的收发、重连、前台服务保活、自动任务运行态与急停实际发送。

---

## 原生 App 使用与说明

- **安装**：`adb install -r dist\qingliu-serial-1.0.0-debug.apk`，或直接拷贝 APK 到手机安装（需允许“安装未知来源应用”）。
- **首次使用**：启动引导页授予蓝牙权限（Android 12+ 为“附近设备”，Android 11 及以下为位置信息；Android 13+ 通知权限可选）→ 扫描附近设备 → 保存设备档案 → 连接 → 在终端收发或使用快捷命令。
- **默认策略**（用户未拍板 D-01 ~ D-14，按默认实现）：普通命令默认先预览（可在设置关闭）；高风险与急停指令需按住 1.5 秒确认，急停为独立按钮；同帧冷却 800 ms、指令最小间隔 100 ms；自动任务只允许普通指令，支持循环发送与顺序任务（等待响应/超时重试/连续失败暂停/整组循环，配置本地持久化），断线即停、重连不续跑；清屏不删记录；不预置任何示例设备/命令；不申请网络与存储权限；关闭备份。
- **未验证项**：真机已验证扫描、页面交互、权限、SAF 导入导出与连接失败路径，但现场无蓝牙串口模块，**SPP/BLE 连接成功后的收发、重连、前台服务保活、自动任务运行态与急停实际发送尚未实机验证**；详细差异与限制见 `docs/05-原生实现说明.md`。

---

## 后续可做

1. 连接真实蓝牙串口模块补验收发/重连/自动任务运行态；若某模块连接失败，在「设备档案」中调整 SPP/BLE UUID、写入需响应与帧结束规则。
2. 有硬件资料（蓝牙模块型号、指令表、协议参数 / 是否 Modbus RTU）可发来，用于适配默认档案与快捷命令模板。
3. 需要正式发布时补 release 签名、版本号、隐私说明，并复核 MIUIX 的 GitHub LICENSE。

---

## 关联文档

- [01 调研补充与技术选型](docs/01-调研补充与技术选型.md)
- [02 架构与详细设计](docs/02-架构与详细设计.md)
- [03 页面清单与需求追踪](docs/03-页面清单与需求追踪.md)
- [04 原型使用与验证记录](docs/04-原型使用与验证记录.md)
- [05 原生实现说明](docs/05-原生实现说明.md)
