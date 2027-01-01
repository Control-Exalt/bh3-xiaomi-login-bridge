#!/usr/bin/env python3
"""Per-user Xiaomi session helper: single-line JSON on stdout.

Usage:
  python3 mi_session.py [--run-dir DIR] [uuid serviceToken]

Security rule: all account/cookie/data lookups are confined to RUN_DIR.
If explicit serviceToken is passed and fails, passToken cookie fallback only uses
RUN_DIR/xiaomi_cookies.moz (belonging to the same QQ user's earlier QR login).
It NEVER reads another run_dir or a shared global account file.
"""

import json
import os
import sys
import time

import mi_service as ms


def save_user_account(uuid, st):
    try:
        with open(ms.ACCOUNT_FILE, "w", encoding="utf-8") as f:
            json.dump({"uuid": str(uuid), "serviceToken": str(st or ""), "saved_at": int(time.time())}, f)
        os.chmod(ms.ACCOUNT_FILE, 0o600)
    except Exception:
        pass


def save_private_result(res):
    try:
        path = os.path.join(ms.RUN_DIR, "last_session_private.json")
        with open(path, "w", encoding="utf-8") as f:
            json.dump({"res": res, "ts": int(time.time())}, f)
        os.chmod(path, 0o600)
        with open(os.path.join(ms.RUN_DIR, "last_session_result.json"), "w", encoding="utf-8") as f:
            json.dump({"ok": res.get("ok"), "uid": res.get("uid"), "nickname": res.get("nickname"), "ts": int(time.time())}, f)
    except Exception:
        pass


def get_session(custom_uuid=None, custom_st=None):
    candidates = []
    if custom_uuid and custom_st:
        candidates.append((str(custom_uuid), str(custom_st)))

    # Fall back to this user's own mi_account.json (only if different from custom token)
    if os.path.exists(ms.ACCOUNT_FILE):
        try:
            with open(ms.ACCOUNT_FILE, encoding="utf-8") as f:
                acc = json.load(f)
            pair = (str(acc.get("uuid") or ""), str(acc.get("serviceToken") or ""))
            if pair[0] and pair[1] and pair not in candidates:
                candidates.append(pair)
        except Exception:
            pass

    for u, t in candidates:
        try:
            res = ms.run_java_bridge(["session", u, t])
            if res.get("ok") and res.get("session"):
                save_user_account(u, res.get("serviceToken") or t)
                save_private_result(res)
                return res
        except Exception:
            continue

    # PassToken cookie -> OAuth code -> fresh mio login, strictly within RUN_DIR
    if os.path.exists(ms.COOKIE_FILE):
        try:
            opener, _ = ms.make_opener(ms.COOKIE_FILE)
            code, _state, _info = ms.fetch_oauth_code(opener)
            if code:
                res = ms.run_java_bridge(["login", code])
                if res.get("ok") and res.get("session"):
                    save_user_account(res.get("uid"), res.get("serviceToken"))
                    save_private_result(res)
                    return res
                return {
                    "ok": False,
                    "need_qr": True,
                    "stage": res.get("stage"),
                    "retCode": res.get("retCode"),
                    "msg": res.get("msg", "login failed"),
                }
        except Exception as e:
            return {"ok": False, "need_qr": True, "error": str(e)}

    return {"ok": False, "need_qr": True, "error": "no cached credential"}


if __name__ == "__main__":
    run_dir_arg, rest = ms.extract_run_dir_arg(sys.argv[1:])
    ms.configure_paths(run_dir_arg)
    out = get_session(rest[0] if len(rest) > 0 else None, rest[1] if len(rest) > 1 else None)
    print(json.dumps(out, ensure_ascii=False))
