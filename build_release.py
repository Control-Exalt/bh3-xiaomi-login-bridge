#!/usr/bin/env python3
"""Build versioned prebuilt runtime zip packages for bh3-xiaomi-login-bridge.

Outputs into dist/:
  bh3-xiaomi-runtime-v<VER>-linux-x64.zip   (libmio... -> libmilinkconnection.so & libconnectionbase.so)
  bh3-xiaomi-runtime-v<VER>-windows-x64.zip (milinkconnection.dll & connectionbase.dll)
  SHA256SUMS.txt

Each zip contains ONLY self-built bridge code and scripts (top folder: bh3-xiaomi-login-bridge/).
It intentionally excludes Xiaomi's proprietary mio_sdk_base.jar, other Maven jars and JDK17;
those are fetched and hash-verified on target machine via:
  python3 setup_bridge.py --runtime-only
"""

import argparse
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile


def sha256_file(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for c in iter(lambda: f.read(65536), b""):
            h.update(c)
    return h.hexdigest()


def copy_sources(src_root, stage_root):
    for fn in ("mi_service.py", "mi_session.py", "setup_bridge.py", "README.md", "VERSION", ".gitignore"):
        p = os.path.join(src_root, fn)
        if os.path.isfile(p):
            shutil.copy2(p, os.path.join(stage_root, fn))
    for sub in ("java", "native"):
        shutil.copytree(os.path.join(src_root, sub), os.path.join(stage_root, sub),
                        ignore=shutil.ignore_patterns("__pycache__", "*.so", "*.dll", "mio_conn_linux.c"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", default=os.path.dirname(os.path.abspath(__file__)))
    ap.add_argument("--out", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "dist"))
    ap.add_argument("--jdk-home", default=os.environ.get("JDK_HOME") or "")
    ap.add_argument("--mingw-gcc", default="x86_64-w64-mingw32-gcc")
    ap.add_argument("--win-jni-include", default="")
    args = ap.parse_args()

    src = os.path.abspath(args.src)
    out = os.path.abspath(args.out)
    os.makedirs(out, exist_ok=True)
    ver = open(os.path.join(src, "VERSION"), encoding="utf-8").read().strip()
    env = dict(os.environ)
    if args.jdk_home:
        env["JDK_HOME"] = os.path.abspath(args.jdk_home)

    work = tempfile.mkdtemp(prefix="mi_rel_build_")
    made = []
    try:
        built_jars = {}
        for plat in ("linux", "windows"):
            stage_base = os.path.join(work, plat)
            stage = os.path.join(stage_base, "bh3-xiaomi-login-bridge")
            os.makedirs(stage, exist_ok=True)
            copy_sources(src, stage)

            cmd = [sys.executable, os.path.join(stage, "setup_bridge.py"), "--base-dir", stage, "--target", plat]
            if plat == "linux":
                subprocess.run(cmd, check=True, cwd=stage, env=env)
            else:
                # Reuse downloaded & hash-verified jars from Linux build so all jars verified once
                lib_src = os.path.join(work, "linux", "bh3-xiaomi-login-bridge", "lib")
                os.makedirs(os.path.join(stage, "lib"), exist_ok=True)
                for fn in os.listdir(lib_src):
                    if fn.endswith(".jar") and fn != "mio-bridge.jar":
                        shutil.copy2(os.path.join(lib_src, fn), os.path.join(stage, "lib", fn))
                cmd += ["--skip-download", "--cross-cc", args.mingw_gcc]
                if args.win_jni_include:
                    cmd += ["--win-jni-include", args.win_jni_include]
                subprocess.run(cmd, check=True, cwd=stage, env=env)

            # Clean package with only prebuilt bridge (no downloaded jars, no JDK)
            pkg_root = os.path.join(work, plat + "_pkg")
            pkg = os.path.join(pkg_root, "bh3-xiaomi-login-bridge")
            os.makedirs(os.path.join(pkg, "lib"), exist_ok=True)
            os.makedirs(os.path.join(pkg, "native"), exist_ok=True)
            for fn in ("VERSION", "README.md", "mi_service.py", "mi_session.py", "setup_bridge.py"):
                shutil.copy2(os.path.join(stage, fn), os.path.join(pkg, fn))
            shutil.copy2(os.path.join(stage, "lib", "mio-bridge.jar"), os.path.join(pkg, "lib", "mio-bridge.jar"))
            if plat == "linux":
                for n in ("libmilinkconnection.so", "libconnectionbase.so"):
                    shutil.copy2(os.path.join(stage, "native", n), os.path.join(pkg, "native", n))
                os.chmod(os.path.join(pkg, "native", "libmilinkconnection.so"), 0o755)
                os.chmod(os.path.join(pkg, "native", "libconnectionbase.so"), 0o755)
            else:
                for n in ("milinkconnection.dll", "connectionbase.dll"):
                    shutil.copy2(os.path.join(stage, "native", n), os.path.join(pkg, "native", n))

            zip_name = f"bh3-xiaomi-runtime-v{ver}-{plat}-x64.zip"
            zip_path = os.path.join(out, zip_name)
            with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
                for dp, _dn, fnames in sorted(os.walk(pkg_root)):
                    for f in sorted(fnames):
                        full = os.path.join(dp, f)
                        rel = os.path.relpath(full, pkg_root).replace(os.sep, "/")
                        zi = zipfile.ZipInfo(rel)
                        st = os.stat(full)
                        zi.external_attr = ((st.st_mode & 0xFFFF) << 16)
                        with open(full, "rb") as fp:
                            zf.writestr(zi, fp.read())
            made.append(zip_name)
            print(f"[zip] {zip_path} ({os.path.getsize(zip_path)} bytes)")

        sums_path = os.path.join(out, "SHA256SUMS.txt")
        with open(sums_path, "w", encoding="utf-8") as f:
            for name in made:
                f.write(f"{sha256_file(os.path.join(out, name))}  {name}\n")
        print(f"[done] SHA256SUMS -> {sums_path}")
    finally:
        shutil.rmtree(work, ignore_errors=True)


if __name__ == "__main__":
    main()
