# bh3-xiaomi-login-bridge

崩坏三小米渠道服无头登录桥（Android 小米联运 SDK → Linux / Windows 原生运行）。

## 原理与平台支持

小米联运 SDK `mio_sdk_base.jar` 本身是**纯 Java** 实现，只是在 Android 原生网络层调用两个 JNI 库（`milinkconnection` 与 `connectionbase`）。
本仓库用纯 C 实现了这两个 JNI 库的 Socket 连接桥（源码 `native/mi_conn.c`），因此：

- **Linux (x86_64)**：编译为 `libmilinkconnection.so` / `libconnectionbase.so`，可直接运行。
- **Windows (x64)**：同一套 C 源码的 Winsock2/Win32 分支交叉编译为 `milinkconnection.dll` / `connectionbase.dll`，可在原生 Windows（无 WSL、无 Docker）运行，后端进程隐藏窗口。
- **JDK**：需要 JDK 17+（脚本自动检测；若系统没有，可一键下载便携 Temur JDK 17 到本地目录，无需管理员权限或系统安装）。
- **Python**：Python 3.10+（仅用标准库，无需 pip 安装任何包）。

> 小米专有 SDK `mio_sdk_base.jar` 属于小米专有组件，仓库与预编译 zip **均不内置**该 jar；脚本运行时会从公开的开源扫码模拟项目地址下载并校验 SHA256 后使用。

## 目录与命令

文件说明：

- `mi_service.py`：扫码登录、轮询 OAuth 票据并换出 `serviceToken`（支持 `--run-dir DIR` 多用户隔离）。
- `mi_session.py`：用缓存票据刷新/获取登录 session（支持传入 `<uuid> <serviceToken>` 与 `--run-dir DIR`）。
- `setup_bridge.py`：环境准备脚本（跨平台编译 / 预编译补全 / 拉取便携 JDK 17）。
- `build_release.py`：维护者打包脚本，用于产出 GitHub Release 的分平台预编译运行时 zip。
- `native/mi_conn.c`、`java/MioBridge.java`、`java/stubs/`：JNI 桥与 Android 依赖桩源码。

### 1. 普通用户：使用预编译运行时（推荐）

自动部署由 Mys 插件完成，也可手动执行：

```bash
# 1) 解压对应平台 zip 到目标目录（解压后目录含 setup_bridge.py）
# Linux 示例：
unzip bh3-xiaomi-runtime-v1.0.0-linux-x64.zip -d bridge_parent
cd bridge_parent/bh3-xiaomi-login-bridge

# 2) 拉取并按 SHA256 校验 5 个依赖 jar（不编译，秒级完成）
python3 setup_bridge.py --base-dir "$PWD" --runtime-only

# 3) 若机器上没有 JDK 17，可选拉取便携 JDK 17 到同级目录（--jdk-dir 可自定义）
python3 setup_bridge.py --base-dir "$PWD" --fetch-jdk-only --jdk-dir ../jdk17
```

Windows PowerShell 对应命令：

```powershell
Expand-Archive bh3-xiaomi-runtime-v1.0.0-windows-x64.zip -DestinationPath bridge_parent
cd bridge_parent\bh3-xiaomi-login-bridge
python setup_bridge.py --base-dir "$PWD" --runtime-only
python setup_bridge.py --base-dir "$PWD" --fetch-jdk-only --jdk-dir ..\jdk17
```

> 国内网络访问 GitHub 较慢时，`setup_bridge.py` 会自动尝试 GitHub 加速镜像并在失败后回退直连（所有下载都强制 SHA256 校验，镜像只作传输通道）。也可以用 `--proxy http://127.0.0.1:7890` 指定代理，或用 `--jdk-url` / 环境变量 `MI_JDK_URL` 指定自定义 JDK 镜像地址。

### 2. 开发者：从源码完整构建

```bash
# Linux（需 python3 + gcc + JDK17）
python3 setup_bridge.py --target linux

# Windows 本机（需 python + MinGW-w64 gcc + JDK17，JDK 自带 include/win32/jni_md.h 会自动识别）
python setup_bridge.py --target windows

# Linux 交叉编译 Windows 产物（需 mingw-w64 gcc 和 Windows 版 jni_md.h）
python3 setup_bridge.py --target windows \
  --cross-cc x86_64-w64-mingw32-gcc \
  --win-jni-include /path/to/win_jni_headers

# 打包两个平台的 GitHub Release 预编译 zip 到 dist/
python3 build_release.py --jdk-home /path/to/jdk17 \
  --mingw-gcc x86_64-w64-mingw32-gcc \
  --win-jni-include /path/to/win_jni_headers
```

## 多用户隔离与安全约定

- 默认不隔离时使用 `<bridge>/run` 作为状态目录；调用方传入 `--run-dir <目录>`（或环境变量 `MI_RUN_DIR`）后：
  - 二维码图片 `xiaomi_qr.png`、轮询状态 `qr_state.json`、Cookie 与缓存 `mi_account.json` 全部写入该独立目录；
  - 扫码后台 `poll_worker` 子进程同样继承 `--run-dir` 与 `MI_RUN_DIR`，不会串到别的 QQ 用户或全局目录。
- 账号票据文件权限为 `0600`，运行目录为 `0700`（Windows 下权限设置自动跳过，不影响运行）。

## 许可与合规

- 本仓库自研部分（C JNI 桥、Java 桩与桥接器、Python 脚本）供学习交流使用。
- `mio_sdk_base.jar` 为小米公司专有 SDK，版权归属原权利人；使用者需自行承担使用小米渠道登录带来的账号风控与合规责任。
