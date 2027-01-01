#!/usr/bin/env python3
"""Build or prepare bh3-xiaomi-login-bridge (Linux .so / Windows .dll, cross-platform).

Modes:
  Full build (default): download 5 jars (SHA256 verified), compile native socket lib, compile mio-bridge.jar.
  Prebuilt mode (--runtime-only): only download & verify missing jars; requires prebuilt mio-bridge.jar and
      native lib in base-dir. Skips gcc/javac completely (fastest path for end-user auto-setup).
  Fetch JDK mode (--fetch-jdk-only --jdk-dir DIR): download and extract portable JDK 17 for host OS/arch.

Usage:
  python3 setup_bridge.py [--base-dir DIR] [--proxy http://...]
  python3 setup_bridge.py --base-dir DIR --runtime-only
  python3 setup_bridge.py --target windows --cross-cc x86_64-w64-mingw32-gcc --win-jni-include DIR
  python3 setup_bridge.py --fetch-jdk-only --jdk-dir DIR [--jdk-url URL]

Environment:
  JDK_HOME / JAVA_HOME : JDK 17 directory used for building or running
  MI_JAVAC             : explicit javac executable
  MI_JDK_URL           : override default Temurin JDK download URL
"""

import argparse
import hashlib
import json
import os
import platform
import shutil
import subprocess
import sys
import tarfile
import tempfile
import urllib.request
import zipfile

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
JAR_NAMES = [
    "mio-bridge.jar",
    "mio_sdk_base.jar",
    "protobuf-java.jar",
    "eventbus-3.0.0.jar",
    "org-json.jar",
    "gson.jar",
]

PINNED_JARS = {
    "eventbus-3.0.0.jar": [
        "https://repo1.maven.org/maven2/org/greenrobot/eventbus/3.0.0/eventbus-3.0.0.jar",
        "180d4212467df06f2fbc9c8d8a2984533ac79c87769ad883bc421612f0b4e17c"
    ],
    "gson.jar": [
        "https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar",
        "4241c14a7727c34feea6507ec801318a3d4a90f070e4525681079fb94ee4c593"
    ],
    "org-json.jar": [
        "https://repo1.maven.org/maven2/org/json/json/20220320/json-20220320.jar",
        "1edf7fcea79a16b8dfdd3bc988ddec7f8908b1f7762fdf00d39acb037542747a"
    ],
    "protobuf-java.jar": [
        "https://repo1.maven.org/maven2/com/google/protobuf/protobuf-java/3.19.6/protobuf-java-3.19.6.jar",
        "6a9a2dff91dcf71f85be71ae971f6164b5a631dcd34bff08f0618535ca44ad02"
    ],
    "mio_sdk_base.jar": [
        "https://raw.githubusercontent.com/Haocen2004/bh3_login_simulation/master/mi_sdk/libs/mio_sdk_base_3.2.8.2_12871.jar",
        "51d55a7b4b983ff1daa862cd81bebe3e9aec2453bdff3b7d655245d6233d8267"
    ]
}

def sha256_of(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def host_os():
    return "windows" if os.name == "nt" else "linux"


def native_artifacts(target):
    return ["libmilinkconnection.so", "libconnectionbase.so"] if target == "linux" else ["milinkconnection.dll", "connectionbase.dll"]


GH_MIRRORS = ["https://gh-proxy.com/"]


def expand_urls(url):
    if url.startswith("https://github.com/") or url.startswith("https://raw.githubusercontent.com/") or url.startswith("https://objects.githubusercontent.com/"):
        return [m + url for m in GH_MIRRORS] + [url]
    return [url]


def download_one(url, dest, proxy="", timeout_s=90):
    if shutil.which("curl"):
        cmd = ["curl", "-fL", "--connect-timeout", "10", "-m", str(timeout_s), "--retry", "1", "-sS", "-o", dest]
        if proxy:
            cmd += ["-x", proxy]
        cmd.append(url)
        subprocess.run(cmd, check=True)
        return
    handlers = [urllib.request.ProxyHandler({"http": proxy, "https": proxy})] if proxy else []
    opener = urllib.request.build_opener(*handlers)
    req = urllib.request.Request(url, headers={"User-Agent": "bh3-xiaomi-login-bridge/1.0"})
    with opener.open(req, timeout=timeout_s) as resp, open(dest, "wb") as out:
        shutil.copyfileobj(resp, out)


def download(url, dest, proxy="", timeout_s=90):
    candidates = expand_urls(url)
    last_err = None
    for u in candidates:
        try:
            download_one(u, dest, proxy, timeout_s)
            return u
        except Exception as e:
            last_err = e
            try:
                if os.path.isfile(dest):
                    os.remove(dest)
            except OSError:
                pass
    raise RuntimeError(f"所有下载源均失败（{url}）：{last_err}")


def find_javac(base):
    exe = ".exe" if os.name == "nt" else ""
    explicit = os.environ.get("MI_JAVAC")
    if explicit and os.path.isfile(explicit):
        return explicit
    homes = []
    for h in (os.environ.get("JDK_HOME"), os.environ.get("JAVA_HOME")):
        if h:
            homes.append(h)
    homes.append(os.path.join(base, "jdk17"))
    homes.append(os.path.join(os.path.dirname(os.path.abspath(base)), "jdk17"))
    for home in homes:
        cand = os.path.join(home, "bin", "javac" + exe)
        if os.path.isfile(cand):
            return cand
    found = shutil.which("javac")
    if found:
        return found
    raise RuntimeError("未找到 javac，请安装 JDK 17 或用 --fetch-jdk-only 获取便携 JDK，或设置 JDK_HOME")


def find_jar_tool(javac_path):
    exe = ".exe" if os.name == "nt" else ""
    cand = os.path.join(os.path.dirname(javac_path), "jar" + exe)
    if os.path.isfile(cand):
        return cand
    found = shutil.which("jar")
    if not found:
        raise RuntimeError("未找到 jar 打包工具，请确认 JDK 17 完整安装")
    return found


def fetch_portable_jdk(jdk_dir, jdk_url="", proxy=""):
    target = host_os()
    arch = "aarch64" if platform.machine().lower() in ("arm64", "aarch64") else "x64"
    exe = ".exe" if target == "windows" else ""
    target_java = os.path.join(jdk_dir, "bin", "java" + exe)
    if os.path.isfile(target_java):
        print(f"[jdk] 便携 JDK 已存在：{jdk_dir}")
        return jdk_dir
    custom_url = jdk_url or os.environ.get("MI_JDK_URL") or ""
    urls_to_try = []
    if custom_url:
        urls_to_try.extend(expand_urls(custom_url))
    else:
        api_url = f"https://api.adoptium.net/v3/assets/latest/17/hotspot?architecture={arch}&image_type=jdk&os={target}"
        try:
            tmp_json = tempfile.mktemp(suffix=".json")
            download_one(api_url, tmp_json, proxy, timeout_s=30)
            with open(tmp_json, encoding="utf-8") as jf:
                assets = json.load(jf)
            os.remove(tmp_json)
            pkg_link = assets[0]["binary"]["package"]["link"]
            urls_to_try.extend(expand_urls(pkg_link))
        except Exception:
            pass
        urls_to_try.append(f"https://api.adoptium.net/v3/binary/latest/17/ga/{target}/{arch}/jdk/hotspot/normal/eclipse")
    urls_to_try = list(dict.fromkeys(urls_to_try))
    os.makedirs(jdk_dir, exist_ok=True)
    parent = os.path.dirname(os.path.abspath(jdk_dir))
    tmp_root = tempfile.mkdtemp(prefix="mi_jdk_dl_", dir=parent)
    archive = os.path.join(tmp_root, "jdk.zip" if target == "windows" else "jdk.tar.gz")
    ext_dir = os.path.join(tmp_root, "extract")
    os.makedirs(ext_dir, exist_ok=True)
    try:
        print(f"[jdk] 下载便携 JDK 17 ({target}/{arch}) ...")
        last_dl_err = None
        for u in urls_to_try:
            try:
                print(f"[jdk] 尝试下载源: {u}")
                download_one(u, archive, proxy, timeout_s=240)
                last_dl_err = None
                break
            except Exception as e:
                last_dl_err = e
                if os.path.isfile(archive):
                    os.remove(archive)
        if last_dl_err is not None:
            raise last_dl_err
        print("[jdk] 解压便携 JDK ...")
        if target == "windows":
            with zipfile.ZipFile(archive, "r") as zf:
                base_real = os.path.realpath(ext_dir)
                for m in zf.infolist():
                    dest = os.path.realpath(os.path.join(ext_dir, m.filename))
                    if not (dest.startswith(base_real + os.sep) or dest == base_real):
                        raise RuntimeError("非法的 JDK zip 路径：" + m.filename)
                zf.extractall(ext_dir)
        else:
            with tarfile.open(archive, "r:gz") as tf:
                try:
                    tf.extractall(ext_dir, filter="data")
                except TypeError:
                    tf.extractall(ext_dir)
        target_java_name = os.path.join("bin", "java" + exe)
        jdk_root = None
        for cur, _dirs, _files in os.walk(ext_dir):
            if os.path.isfile(os.path.join(cur, target_java_name)):
                jdk_root = os.path.abspath(cur)
                break
        if not jdk_root:
            raise RuntimeError("解压后未找到 java 运行时，下载文件可能不是有效的 JDK")
        if os.path.isdir(jdk_dir):
            shutil.rmtree(jdk_dir)
        shutil.move(jdk_root, jdk_dir)
        if os.name != "nt":
            for b in os.listdir(os.path.join(jdk_dir, "bin")):
                bp = os.path.join(jdk_dir, "bin", b)
                if os.path.isfile(bp):
                    os.chmod(bp, 0o755)
    finally:
        shutil.rmtree(tmp_root, ignore_errors=True)
    final_java = os.path.join(jdk_dir, "bin", "java" + exe)
    if not os.path.isfile(final_java):
        raise RuntimeError("便携 JDK 安装校验失败")
    print(f"[jdk] 便携 JDK 就绪：{jdk_dir}")
    return jdk_dir


def compile_native(target, base, native_dir, cross_cc="", win_jni_include=""):
    os.makedirs(native_dir, exist_ok=True)
    src = os.path.join(base, "native", "mi_conn.c")
    if not os.path.isfile(src):
        raise RuntimeError("缺少源码 native/mi_conn.c")

    if target == "linux":
        cc = cross_cc or shutil.which("gcc") or shutil.which("cc")
        if not cc:
            raise RuntimeError("未找到 gcc，请先安装 gcc（或直接使用预编译运行时包）")
        javac = find_javac(base)
        java_home = os.path.dirname(os.path.dirname(os.path.abspath(javac)))
        inc1, inc2 = os.path.join(java_home, "include"), os.path.join(java_home, "include", "linux")
        so_out = os.path.join(native_dir, "libmilinkconnection.so")
        subprocess.run([cc, "-shared", "-fPIC", "-O2", "-I" + inc1, "-I" + inc2, src, "-o", so_out, "-lpthread"], check=True)
        shutil.copyfile(so_out, os.path.join(native_dir, "libconnectionbase.so"))
        os.chmod(so_out, 0o755)
        os.chmod(os.path.join(native_dir, "libconnectionbase.so"), 0o755)
        return

    cc = cross_cc or os.environ.get("MI_WIN_CC") or ""
    if not cc:
        cc = shutil.which("x86_64-w64-mingw32-gcc") or (shutil.which("gcc") if host_os() == "windows" else None)
    if not cc:
        raise RuntimeError("未找到 Windows C 编译器（请安装 MinGW-w64 或传入 --cross-cc）")
    javac = find_javac(base)
    java_home = os.path.dirname(os.path.dirname(os.path.abspath(javac)))
    inc1 = os.path.join(java_home, "include")
    win_inc_in_jdk = os.path.join(inc1, "win32")
    inc_md = win_inc_in_jdk if os.path.isfile(os.path.join(win_inc_in_jdk, "jni_md.h")) else win_jni_include
    if not (inc_md and os.path.isfile(os.path.join(inc_md, "jni_md.h"))):
        raise RuntimeError("交叉编译 Windows 需要 Windows 版 jni_md.h，请传入 --win-jni-include DIR")
    dll_out = os.path.join(native_dir, "milinkconnection.dll")
    subprocess.run([cc, "-shared", "-static", "-O2", "-I" + inc_md, "-I" + inc1, src, "-o", dll_out, "-lws2_32"], check=True)
    shutil.copyfile(dll_out, os.path.join(native_dir, "connectionbase.dll"))


def compile_java_bridge(base, lib_dir, build_dir):
    os.makedirs(lib_dir, exist_ok=True)
    javac = find_javac(base)
    jar_bin = find_jar_tool(javac)
    classes_dir = os.path.join(build_dir, "classes")
    stubs_src_dir = os.path.join(base, "java", "stubs")
    if os.path.isdir(classes_dir):
        shutil.rmtree(classes_dir)
    os.makedirs(classes_dir, exist_ok=True)

    sdk_cp = os.pathsep.join([
        os.path.join(lib_dir, "mio_sdk_base.jar"),
        os.path.join(lib_dir, "protobuf-java.jar"),
        os.path.join(lib_dir, "eventbus-3.0.0.jar"),
        os.path.join(lib_dir, "org-json.jar"),
        os.path.join(lib_dir, "gson.jar"),
    ])
    java_sources = []
    for root, _dirs, files in os.walk(stubs_src_dir):
        for f in files:
            if f.endswith(".java"):
                java_sources.append(os.path.join(root, f))
    shadow_java = os.path.join(base, "java", "src_shadow", "com", "xiaomi", "gamecenter", "sdk", "utils", "ReporterUtils.java")
    java_sources.append(shadow_java)
    print(f"[java] 编译 {len(java_sources)} 个桩源码文件 ...")
    subprocess.run([
        javac, "-encoding", "UTF-8", "-nowarn", "-proc:none",
        "-cp", sdk_cp, "-d", classes_dir,
    ] + java_sources, check=True)

    cp = classes_dir + os.pathsep + sdk_cp
    print("[java] 编译 MioBridge.java ...")
    subprocess.run([
        javac, "-encoding", "UTF-8", "-nowarn",
        "-cp", cp, "-d", classes_dir,
        os.path.join(base, "java", "MioBridge.java"),
    ], check=True)

    bridge_jar = os.path.join(lib_dir, "mio-bridge.jar")
    print("[java] 打包 mio-bridge.jar ...")
    subprocess.run([jar_bin, "cf", bridge_jar, "-C", classes_dir, "."], check=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-dir", default=BASE_DIR)
    parser.add_argument("--proxy", default=os.environ.get("MI_PROXY") or os.environ.get("HTTPS_PROXY") or os.environ.get("HTTP_PROXY") or "")
    parser.add_argument("--runtime-only", action="store_true", help="Only download jars; require prebuilt native lib and mio-bridge.jar")
    parser.add_argument("--skip-download", action="store_true")
    parser.add_argument("--target", default="auto", choices=["auto", "linux", "windows"])
    parser.add_argument("--cross-cc", default="")
    parser.add_argument("--win-jni-include", default="")
    parser.add_argument("--fetch-jdk-only", action="store_true")
    parser.add_argument("--jdk-dir", default="")
    parser.add_argument("--jdk-url", default="")
    args = parser.parse_args()

    if args.fetch_jdk_only:
        jd = args.jdk_dir or os.path.join(os.path.abspath(args.base_dir), "jdk17")
        fetch_portable_jdk(jd, args.jdk_url, args.proxy)
        return

    target = host_os() if args.target == "auto" else args.target
    base = os.path.abspath(args.base_dir)
    lib_dir = os.path.join(base, "lib")
    native_dir = os.path.join(base, "native")
    build_dir = os.path.join(base, "build")
    os.makedirs(lib_dir, exist_ok=True)
    os.makedirs(native_dir, exist_ok=True)

    if not args.skip_download:
        for name, (url, expected) in PINNED_JARS.items():
            dest = os.path.join(lib_dir, name)
            if os.path.isfile(dest) and sha256_of(dest) == expected:
                print(f"[deps] {name} 已存在且哈希匹配，跳过下载")
                continue
            tmp = dest + ".part"
            print(f"[deps] 下载 {name} ...")
            download(url, tmp, args.proxy)
            digest = sha256_of(tmp)
            if digest != expected:
                try:
                    os.remove(tmp)
                except OSError:
                    pass
                raise RuntimeError(f"{name} SHA256 校验失败: {digest} != {expected}")
            os.replace(tmp, dest)
            print(f"[deps] {name} 校验通过")

    need_native = [os.path.join(native_dir, n) for n in native_artifacts(target)]
    bridge_jar = os.path.join(lib_dir, "mio-bridge.jar")

    if args.runtime_only:
        missing = [p for p in need_native + [bridge_jar] if not os.path.isfile(p)]
        if missing:
            raise RuntimeError("预编译产物缺失（缺少 " + ", ".join(os.path.basename(x) for x in missing) + "），请换用完整构建")
        print(f"[done] 预编译运行时依赖就绪（{target}）：{base}")
        return

    compile_native(target, base, native_dir, args.cross_cc, args.win_jni_include)
    compile_java_bridge(base, lib_dir, build_dir)
    print(f"[ok] 构建完成 ({target}) -> {bridge_jar}")


if __name__ == "__main__":
    main()
