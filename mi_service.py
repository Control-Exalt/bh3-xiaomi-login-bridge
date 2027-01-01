#!/usr/bin/env python3
"""Xiaomi passport QR login -> OAuth code -> mio session bridge client (stdlib only).

Bridge installation directory (BASE) is resolved from this file location.
Per-user runtime state directory (RUN_DIR) is resolved from --run-dir or MI_RUN_DIR,
defaulting to <BASE>/run so each caller/QQ account never shares cookies or state files.
"""

import http.cookiejar
import json
import os
import secrets
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

BASE = os.path.dirname(os.path.abspath(__file__))
RUN_DIR = ""
DATA_DIR = ""
COOKIE_FILE = ""
QR_COOKIE_FILE = ""
STATE_FILE = ""
LOG_FILE = ""
ACCOUNT_FILE = ""
RESULT_FILE = ""

UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

JAR_NAMES = [
    "mio-bridge.jar",
    "mio_sdk_base.jar",
    "protobuf-java.jar",
    "eventbus-3.0.0.jar",
    "org-json.jar",
    "gson.jar",
]


def extract_run_dir_arg(argv=None):
    argv = list(sys.argv if argv is None else argv)
    run_dir = None
    rest = []
    i = 0
    while i < len(argv):
        arg = argv[i]
        if arg == "--run-dir" and i + 1 < len(argv):
            run_dir = argv[i + 1]
            i += 2
            continue
        if arg.startswith("--run-dir="):
            run_dir = arg.split("=", 1)[1]
            i += 1
            continue
        rest.append(arg)
        i += 1
    return run_dir, rest


def configure_paths(run_dir=None):
    global RUN_DIR, DATA_DIR, COOKIE_FILE, QR_COOKIE_FILE, STATE_FILE, LOG_FILE, ACCOUNT_FILE, RESULT_FILE
    chosen = run_dir or os.environ.get("MI_RUN_DIR") or os.path.join(BASE, "run")
    RUN_DIR = os.path.abspath(chosen)
    DATA_DIR = os.path.abspath(os.environ.get("MI_DATA_DIR") or os.path.join(RUN_DIR, "data"))
    os.makedirs(RUN_DIR, exist_ok=True)
    os.makedirs(DATA_DIR, exist_ok=True)
    try:
        safe_chmod(RUN_DIR, 0o700)
        safe_chmod(DATA_DIR, 0o700)
    except OSError:
        pass
    COOKIE_FILE = os.path.join(RUN_DIR, "xiaomi_cookies.moz")
    QR_COOKIE_FILE = os.path.join(RUN_DIR, "qr_cookies.moz")
    STATE_FILE = os.path.join(RUN_DIR, "qr_state.json")
    LOG_FILE = os.path.join(RUN_DIR, "qr_poll.log")
    ACCOUNT_FILE = os.path.join(RUN_DIR, "mi_account.json")
    RESULT_FILE = os.path.join(RUN_DIR, "last_session_result.json")


def find_java():
    exe = ".exe" if os.name == "nt" else ""
    env_java = os.environ.get("MI_JAVA_BIN") or os.environ.get("JAVA_BIN")
    if env_java and os.path.isfile(env_java):
        return os.path.abspath(env_java)
    for home in (os.environ.get("JAVA_HOME"), os.environ.get("JDK_HOME")):
        if home:
            cand = os.path.join(home, "bin", "java" + exe)
            if os.path.isfile(cand):
                return os.path.abspath(cand)
    for base_dir in (BASE, os.path.dirname(BASE)):
        bundled = os.path.join(base_dir, "jdk17", "bin", "java" + exe)
        if os.path.isfile(bundled):
            return os.path.abspath(bundled)
    found = shutil.which("java")
    if found:
        return os.path.abspath(found)
    raise RuntimeError("未找到 Java 运行时，请安装 JDK/JRE 17 或设置 MI_JAVA_BIN")


def safe_chmod(path, mode):
    try:
        os.chmod(path, mode)
    except OSError:
        pass


def log(msg):
    line = f"[{time.strftime('%H:%M:%S')}] {msg}"
    print(line, file=sys.stderr, flush=True)
    try:
        with open(LOG_FILE, "a", encoding="utf-8") as f:
            f.write(line + "\n")
    except Exception:
        pass


def make_opener(cookie_path=None, no_redirect=False):
    if cookie_path and os.path.exists(cookie_path):
        cj = http.cookiejar.MozillaCookieJar(cookie_path)
        try:
            cj.load(ignore_discard=True, ignore_expires=True)
        except Exception as e:
            log(f"load cookies warn: {e}")
    else:
        cj = http.cookiejar.MozillaCookieJar(cookie_path) if cookie_path else http.cookiejar.CookieJar()
    handlers = [urllib.request.HTTPCookieProcessor(cj)]
    if no_redirect:
        class NoRedirect(urllib.request.HTTPRedirectHandler):
            def redirect_request(self, req, fp, code, msg, headers, newurl):
                return None
        handlers.append(NoRedirect())
    opener = urllib.request.build_opener(*handlers)
    opener.addheaders = [
        ("User-Agent", UA),
        ("Accept", "text/html,application/json,*/*"),
        ("Referer", "https://account.xiaomi.com/fe/service/login?sid=passport"),
    ]
    return opener, cj


def save_jar(cj, path):
    if not path or not isinstance(cj, http.cookiejar.MozillaCookieJar):
        return
    cj.save(path, ignore_discard=True, ignore_expires=True)
    safe_chmod(path, 0o600)


def get_json(opener, url, timeout=20):
    r = opener.open(url, timeout=timeout)
    body = r.read().decode("utf-8", "ignore")
    clean = body.replace("&&&START&&&", "", 1).strip()
    try:
        return r.status, json.loads(clean), body
    except Exception:
        return r.status, None, body[:500]


def run_java_bridge(args):
    java_bin = find_java()
    cp = os.pathsep.join(os.path.join(os.path.abspath(BASE), "lib", x) for x in JAR_NAMES)
    lib_dir = os.path.join(os.path.abspath(BASE), "native")
    cmd = [
        java_bin,
        "-XX:+UnlockDiagnosticVMOptions",
        "-XX:-BytecodeVerificationRemote",
        "-Xmx256m",
        "-Xms64m",
        "-cp", cp,
        "-Dfile.encoding=UTF-8",
        "-Dstdout.encoding=UTF-8",
        "-Dstderr.encoding=UTF-8",
        "-Djava.library.path=" + lib_dir,
        "-Dmio.dataDir=" + DATA_DIR,
        "MioBridge",
    ] + list(args)
    env = dict(os.environ)
    env.setdefault("MI_JAVA_BIN", java_bin)
    p = subprocess.run(cmd, cwd=BASE, env=env, capture_output=True, text=True,
                       encoding="utf-8", errors="replace", timeout=75)
    out = p.stdout or ""
    result = None
    for line in out.splitlines():
        if "MIO_RESULT_JSON:" in line:
            result = json.loads(line.split("MIO_RESULT_JSON:", 1)[1].strip())
    if result is None:
        result = {
            "ok": False,
            "error": "no MIO_RESULT_JSON",
            "exit": p.returncode,
            "err_tail": (p.stderr or "")[-800:],
        }
    return result


def start_qr():
    for p in (QR_COOKIE_FILE, STATE_FILE):
        if os.path.exists(p):
            try:
                os.remove(p)
            except Exception:
                pass
    opener, cj = make_opener(QR_COOKIE_FILE)
    url = f"https://account.xiaomi.com/longPolling/loginUrl?sid=passport&_json=true&_dc={int(time.time()*1000)}"
    st, data, raw = get_json(opener, url)
    if not data or not data.get("qr") or not data.get("lp"):
        raise RuntimeError(f"loginUrl failed: {st} {raw[:200]}")
    save_jar(cj, QR_COOKIE_FILE)
    qr_url = data["qr"]
    if not qr_url.startswith("http"):
        qr_url = "https://account.xiaomi.com" + qr_url
    img = opener.open(qr_url, timeout=20).read()
    qr_png = os.path.join(RUN_DIR, "xiaomi_qr.png")
    with open(qr_png, "wb") as f:
        f.write(img)
    safe_chmod(qr_png, 0o644)
    state = {
        "created_at": int(time.time()),
        "timeout": data.get("timeout", 300),
        "lp": data["lp"],
        "loginUrl": data.get("loginUrl"),
        "qr": qr_url,
        "status": "waiting_scan",
        "cookie_file": QR_COOKIE_FILE,
        "qr_png": qr_png,
    }
    with open(STATE_FILE, "w", encoding="utf-8") as f:
        json.dump(state, f, ensure_ascii=False, indent=2)
    safe_chmod(STATE_FILE, 0o600)

    if os.name == "nt":
        popen_flags = {"creationflags": getattr(subprocess, "DETACHED_PROCESS", 8) | getattr(subprocess, "CREATE_NEW_PROCESS_GROUP", 512)}
    else:
        popen_flags = {"start_new_session": True}
    logf = open(LOG_FILE, "a", encoding="utf-8")
    try:
        env = dict(os.environ)
        env["MI_RUN_DIR"] = RUN_DIR
        env["MI_DATA_DIR"] = DATA_DIR
        env["MI_JAVA_BIN"] = find_java()
        proc = subprocess.Popen(
            [sys.executable, os.path.abspath(__file__), "poll_worker", "--run-dir", RUN_DIR],
            stdout=logf, stderr=logf, stdin=subprocess.DEVNULL,
            cwd=BASE, env=env, **popen_flags,
        )
    finally:
        logf.close()
    log(f"started poll_worker pid={proc.pid}, qr saved {len(img)} bytes")
    result = dict(state)
    result["poll_pid"] = proc.pid
    return result


def fetch_oauth_code(opener=None):
    state = secrets.token_hex(16)
    redirect_uri = "http://game.xiaomi.com/oauthcallback/mioauth"
    oauth_url = (
        "https://account.xiaomi.com/oauth2/authorize?client_id=2882303761517516898"
        "&response_type=code&scope=1%203&redirect_uri=" + urllib.parse.quote(redirect_uri, safe="")
        + "&state=" + state
    )
    no_red, cj = make_opener(COOKIE_FILE, no_redirect=True)
    cur_url = oauth_url
    for hop in range(8):
        req = urllib.request.Request(cur_url)
        try:
            resp = no_red.open(req, timeout=20)
            status = resp.getcode()
            body = resp.read().decode("utf-8", "ignore")
            loc = resp.headers.get("Location")
        except urllib.error.HTTPError as e:
            status = e.code
            loc = e.headers.get("Location")
            body = e.read().decode("utf-8", "ignore") if e.fp else ""
        log(f"oauth hop {hop}: status={status} loc={(loc or '')[:120]}")
        if loc and "code=" in loc and (redirect_uri.split("/oauthcallback")[0] in loc or "mioauth" in loc or "code=" in loc):
            parsed = urllib.parse.urlparse(loc)
            qs = urllib.parse.parse_qs(parsed.query)
            code = (qs.get("code") or [None])[0]
            st = (qs.get("state") or [None])[0]
            if code:
                save_jar(cj, COOKIE_FILE)
                return code, st, loc
        if status in (301, 302, 303, 307, 308) and loc:
            cur_url = urllib.parse.urljoin(cur_url, loc)
            continue
        return None, None, f"non-redirect response status={status} body_snip={body[:300]}"
    return None, None, "too many redirects"


def get_account_session(force_refresh=False):
    """Refresh mio session using THIS run_dir's cached account only (never global/other user)."""
    if not os.path.exists(ACCOUNT_FILE):
        return {"ok": False, "need_qr": True, "msg": "尚未绑定小米账号，请先扫码登录"}
    try:
        with open(ACCOUNT_FILE, encoding="utf-8") as f:
            acc = json.load(f)
    except Exception as e:
        return {"ok": False, "need_qr": True, "error": str(e)}
    uuid, st = acc.get("uuid"), acc.get("serviceToken")
    if not uuid or not st:
        return {"ok": False, "need_qr": True, "msg": "小米票据缺失，请重新扫码"}
    res = run_java_bridge(["session", str(uuid), str(st)])
    res["cached_st_used"] = True
    if res.get("ok"):
        res["saved_at"] = int(time.time())
        with open(ACCOUNT_FILE, "w", encoding="utf-8") as f:
            json.dump({"uuid": uuid, "serviceToken": st, "saved_at": int(time.time())}, f)
        safe_chmod(ACCOUNT_FILE, 0o600)
    with open(RESULT_FILE, "w", encoding="utf-8") as f:
        json.dump(res, f, ensure_ascii=False, indent=2)
    safe_chmod(RESULT_FILE, 0o600)
    return res


def poll_worker():
    with open(STATE_FILE, encoding="utf-8") as f:
        st = json.load(f)
    lp = st["lp"]
    deadline = st["created_at"] + int(st.get("timeout", 300))
    opener, cj = make_opener(QR_COOKIE_FILE)
    log("poll_worker begin run_dir=" + RUN_DIR)
    attempts = 0
    while time.time() < deadline:
        attempts += 1
        try:
            r = opener.open(lp, timeout=65)
            body = r.read().decode("utf-8", "ignore")
            clean = body.replace("&&&START&&&", "", 1).strip()
            data = json.loads(clean) if clean.startswith("{") else {}
            code = data.get("code")
            loc = data.get("location")
            log(f"lp attempt {attempts}: http={r.getcode()} code={code} loc={str(loc)[:100]}")
            if loc and (code == 0 or code is None):
                save_jar(cj, QR_COOKIE_FILE)
                try:
                    r2 = opener.open(loc, timeout=25)
                    r2.read()
                    log(f"location follow status={r2.getcode()} final_url={r2.geturl()[:120]}")
                except Exception as e2:
                    log(f"location follow warn: {e2}")
                save_jar(cj, COOKIE_FILE)
                has_pass = any(c.name == "passToken" for c in cj)
                has_uid = any(c.name == "userId" for c in cj)
                st["status"] = "cookie_ok" if (has_pass and has_uid) else "cookie_partial"
                with open(STATE_FILE, "w", encoding="utf-8") as f:
                    json.dump(st, f, ensure_ascii=False, indent=2)
                if has_pass and has_uid:
                    try:
                        code_oauth, stt, info = fetch_oauth_code(opener)
                        log(f"oauth code obtained: {bool(code_oauth)}")
                        if code_oauth:
                            res = run_java_bridge(["login", code_oauth])
                            if res.get("ok"):
                                with open(ACCOUNT_FILE, "w", encoding="utf-8") as f:
                                    json.dump({
                                        "uuid": res["uid"],
                                        "serviceToken": res.get("serviceToken") or "",
                                        "saved_at": int(time.time()),
                                    }, f)
                                safe_chmod(ACCOUNT_FILE, 0o600)
                            with open(os.path.join(RUN_DIR, "last_session_private.json"), "w", encoding="utf-8") as f:
                                json.dump({"res": res, "ts": int(time.time())}, f)
                            safe_chmod(os.path.join(RUN_DIR, "last_session_private.json"), 0o600)
                            log(f"mio login ok={res.get('ok')} stage={res.get('stage')} retCode={res.get('retCode')}")
                            st["status"] = "login_success" if res.get("ok") else "login_failed"
                        else:
                            st["status"] = "oauth_code_failed"
                    except Exception as e3:
                        log(f"post-cookie exchange exception: {e3}")
                        st["status"] = "post_exchange_error"
                        st["error"] = str(e3)
                    with open(STATE_FILE, "w", encoding="utf-8") as f:
                        json.dump(st, f, ensure_ascii=False, indent=2)
                    safe_chmod(STATE_FILE, 0o600)
                    return
            elif code == 70031:
                st["status"] = "expired"
                with open(STATE_FILE, "w", encoding="utf-8") as f:
                    json.dump(st, f, ensure_ascii=False, indent=2)
                log("qr expired code=70031")
                return
            time.sleep(1.5)
        except Exception as e:
            log(f"lp exception attempt {attempts}: {type(e).__name__}: {e}")
            time.sleep(2.0)
    st["status"] = "timeout"
    with open(STATE_FILE, "w", encoding="utf-8") as f:
        json.dump(st, f, ensure_ascii=False, indent=2)
    log("poll_worker timeout")


def main():
    run_dir_arg, argv = extract_run_dir_arg(sys.argv[1:])
    configure_paths(run_dir_arg)
    if argv:
        sys.argv = [os.path.abspath(__file__)] + argv
    mode = argv[0] if argv else "status"
    if mode == "start_qr":
        print(json.dumps(start_qr(), ensure_ascii=False, indent=2))
    elif mode == "poll_worker":
        poll_worker()
    elif mode == "refresh_session":
        print(json.dumps(get_account_session(), ensure_ascii=False))
    elif mode == "status":
        st = json.load(open(STATE_FILE, encoding="utf-8")) if os.path.exists(STATE_FILE) else None
        acc = json.load(open(ACCOUNT_FILE, encoding="utf-8")) if os.path.exists(ACCOUNT_FILE) else None
        print(json.dumps({
            "run_dir": RUN_DIR,
            "qr_state": {k: v for k, v in (st or {}).items() if k != "lp"} or None,
            "has_mi_account": bool(acc),
            "mi_uuid": (acc or {}).get("uuid"),
        }, ensure_ascii=False))
    else:
        raise SystemExit(f"unknown mode: {mode}")


if __name__ == "__main__":
    main()
