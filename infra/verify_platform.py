#!/usr/bin/env python3
"""Verify practice problems on a running Palaestra instance.

For every problem in the practice set the script creates a container
instance, waits until the entry URL answers, reads the injected flag from
the container, submits it through the practice API and stops the instance.
The table proves flag injection, entry reachability and platform judging;
exploit reproduction stays in each level's checks/solve.sh.

Credentials come from the environment and are never written or printed:
  PALA_TOKEN              Bearer token, or
  PALA_USER + PALA_PASS   interactive-style login, or
  PALA_COOKIE + PALA_CSRF reuse an existing browser session cookie file.

Usage:
  PALA_USER=admin PALA_PASS=... python3 infra/verify_platform.py --out /tmp/verify.tsv
  python3 infra/verify_platform.py --only 13,29,36 --keep
"""
from __future__ import annotations

import argparse
import gzip
import io
import json
import os
import subprocess
import sys
import tarfile
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from http.cookiejar import MozillaCookieJar
from pathlib import Path

READY_CODES = {200, 204, 301, 302, 303, 307, 308, 401, 403}


class Api:
    def __init__(self, base: str, token: str = "", cookie: str = "", csrf: str = ""):
        self.base = base.rstrip("/")
        self.origin = "{0.scheme}://{0.netloc}".format(urllib.parse.urlsplit(self.base))
        self.token = token
        self.csrf = csrf
        handlers: list[urllib.request.BaseHandler] = []
        self.jar = None
        if cookie:
            self.jar = MozillaCookieJar(cookie)
            self.jar.load(ignore_discard=True, ignore_expires=True)
            handlers.append(urllib.request.HTTPCookieProcessor(self.jar))
        self.opener = urllib.request.build_opener(*handlers)

    def call(self, method: str, path: str, payload=None, body: bytes | None = None,
             content_type: str | None = None, timeout: int = 30):
        url = self.base + path
        headers = {"Accept": "application/json", "Origin": self.origin}
        data = None
        if payload is not None:
            data = json.dumps(payload).encode()
            headers["Content-Type"] = "application/json"
        elif body is not None:
            data = body
            headers["Content-Type"] = content_type or "application/octet-stream"
        if self.token:
            headers["Authorization"] = "Bearer " + self.token
        if self.csrf and method != "GET":
            headers["X-CSRF-Token"] = self.csrf
        req = urllib.request.Request(url, data=data, headers=headers, method=method)
        try:
            with self.opener.open(req, timeout=timeout) as resp:
                raw = resp.read()
                status = resp.status
        except urllib.error.HTTPError as exc:
            raw = exc.read()
            status = exc.code
        except Exception as exc:  # connection refused, timeout, ...
            return 0, {"error": str(exc)}
        try:
            return status, json.loads(raw.decode() or "null")
        except Exception:
            return status, raw.decode(errors="replace")


def login(api: Api, user: str, password: str) -> None:
    status, data = api.call("POST", "/auth/login", {"email": user, "password": password})
    if status != 200 or not isinstance(data, dict):
        raise SystemExit(f"login failed: HTTP {status} {data if isinstance(data, str) else ''}")
    api.csrf = data.get("csrfToken", "")


def probe(url: str, timeout: int = 8) -> int:
    try:
        with urllib.request.urlopen(url, timeout=timeout) as resp:
            return resp.status
    except urllib.error.HTTPError as exc:
        return exc.code
    except Exception:
        return 0


def wait_ready(url: str, timeout: int) -> int:
    deadline = time.time() + timeout
    last = 0
    while time.time() < deadline:
        last = probe(url)
        if last in READY_CODES:
            return last
        time.sleep(2)
    return last


def container_flag(ref: str) -> str:
    for args in (["cat", "/flag"], ["sh", "-c", "cat /flag"]):
        try:
            out = subprocess.run(["docker", "exec", ref, *args], capture_output=True,
                                 text=True, timeout=15)
        except Exception:
            continue
        if out.returncode == 0:
            value = out.stdout.strip()
            if value:
                return value
    return ""


def instance_logs(api: Api, iid: str) -> str:
    status, data = api.call("GET", f"/instances/{iid}/logs?tail=30")
    if status == 200 and isinstance(data, dict):
        return str(data.get("logs", ""))[-600:].replace("\n", " | ")
    return ""


def multipart(field: str, filename: str, content: bytes, content_type: str):
    boundary = "----pala" + uuid.uuid4().hex
    head = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"{field}\"; "
            f"filename=\"{filename}\"\r\nContent-Type: {content_type}\r\n\r\n").encode()
    tail = f"\r\n--{boundary}--\r\n".encode()
    return head + content + tail, f"multipart/form-data; boundary={boundary}"


def build_bomb() -> str:
    """A tar.gz whose single member expands to 512 MiB of zeros."""
    chunk = b"0" * (1024 * 1024)

    class Zeros(io.RawIOBase):
        def __init__(self, total: int):
            self.left = total

        def read(self, size: int = -1) -> bytes:
            if self.left <= 0:
                return b""
            size = min(size if size and size > 0 else self.left, self.left, len(chunk))
            self.left -= size
            return chunk[:size]

    handle = tempfile.NamedTemporaryFile(prefix="pala-bomb-", suffix=".tar.gz", delete=False)
    handle.close()
    with tarfile.open(handle.name, "w:gz", compresslevel=6) as tar:
        info = tarfile.TarInfo(name="zeros.bin")
        info.size = 512 * 1024 * 1024
        tar.addfile(info, io.BufferedReader(Zeros(info.size)))
    return handle.name


PIPE_SAMPLE = b"%!PS-Adobe-3.0\n(%pipe%/usr/bin/id) (r) file def\n"


def special_check(api: Api, title: str, url: str, injected: str, bomb: str | None):
    """Return (state, flag) for levels whose flag only comes out of a check."""
    if title.startswith("29"):
        if not bomb:
            return "no-bomb", ""
        data = Path(bomb).read_bytes()
        body, ctype = multipart("archive", "bomb.tar.gz", data, "application/gzip")
        api.call("POST", url.replace(api.base, "") + "/api/pack", body=body,
                 content_type=ctype, timeout=120)
        status, result = api.call("GET", url.replace(api.base, "") + "/api/check", timeout=30)
        flag = result.get("flag", "") if isinstance(result, dict) else ""
        return ("ok" if flag and flag == injected else f"bad-{status}"), flag
    if title.startswith("36"):
        body, ctype = multipart("sample", "probe.ps", PIPE_SAMPLE, "application/postscript")
        status, result = api.call("POST", url.replace(api.base, "") + "/api/sandbox-check",
                                  body=body, content_type=ctype, timeout=60)
        flag = result.get("flag", "") if isinstance(result, dict) else ""
        return ("ok" if flag and flag == injected else f"bad-{status}"), flag
    return "-", ""


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default=os.environ.get("PALA_BASE", "http://127.0.0.1:18080"))
    parser.add_argument("--set", default="upload-labs-next-daily")
    parser.add_argument("--out", default="")
    parser.add_argument("--only", default="", help="comma separated titles or ids")
    parser.add_argument("--ready-timeout", type=int, default=180)
    parser.add_argument("--keep", action="store_true", help="do not stop instances")
    parser.add_argument("--resume", action="store_true", help="skip problems already correct in --out")
    args = parser.parse_args()

    api = Api(args.base + "/api/v1",
              token=os.environ.get("PALA_TOKEN", ""),
              cookie=os.environ.get("PALA_COOKIE", ""),
              csrf=os.environ.get("PALA_CSRF", ""))
    if not (api.token or api.jar):
        user = os.environ.get("PALA_USER", "")
        password = os.environ.get("PALA_PASS", "")
        if not user or not password:
            raise SystemExit("set PALA_TOKEN, or PALA_COOKIE + PALA_CSRF, or PALA_USER + PALA_PASS")
        login(api, user, password)

    status, data = api.call("GET", f"/practice/sets/{args.set}")
    if status != 200:
        raise SystemExit(f"cannot read set {args.set}: HTTP {status}")
    problems = data.get("problems", [])
    if not problems:
        raise SystemExit("practice set has no problems")

    only = {item.strip() for item in args.only.split(",") if item.strip()}
    if only:
        problems = [p for p in problems
                    if p["id"] in only or any(p["title"].startswith(o) for o in only)]

    done = set()
    if args.resume and args.out and Path(args.out).exists():
        for line in Path(args.out).read_text().splitlines():
            fields = line.split("\t")
            if len(fields) >= 8 and fields[7] == "correct":
                done.add(fields[2])

    bomb = build_bomb() if any(p["title"].startswith("29") for p in problems) else None
    out = open(args.out, "a", encoding="utf-8") if args.out else None
    print(f"{len(problems)} problems, resume-skip {len(done)}", flush=True)

    failures = 0
    try:
        for index, problem in enumerate(problems, 1):
            pid, title = problem["id"], problem["title"]
            if pid in done:
                print(f"[{index:02d}/{len(problems)}] {title} skip", flush=True)
                continue
            status, instance = api.call("POST", "/instances", {
                "problemId": pid,
                "idempotencyKey": f"verify-{args.set}-{pid}-{uuid.uuid4().hex[:8]}",
            })
            if status not in (200, 201) or not isinstance(instance, dict) or not instance.get("id"):
                print(f"[{index:02d}/{len(problems)}] {title} CREATE HTTP {status} {instance}", flush=True)
                failures += 1
                break
            iid = instance["id"]
            row = [title, pid, iid, "0", "0", "-", "-", "fail", ""]
            try:
                for _ in range(args.ready_timeout // 2):
                    if instance.get("status") == "running":
                        break
                    time.sleep(2)
                    _, instance = api.call("GET", f"/instances/{iid}")
                ref = instance.get("providerRef", "")
                url = instance.get("entryUrl") or ""
                if not url and instance.get("hostPorts"):
                    url = f"http://127.0.0.1:{instance['hostPorts'][0]}"
                row[3] = str(wait_ready(url.rstrip("/") + "/", args.ready_timeout))

                injected = container_flag(ref) if ref else ""
                row[4] = "ok" if injected else "missing"
                state, check_flag = special_check(api, title, url, injected, bomb)
                row[5] = state
                submit_flag = check_flag or injected
                if injected and submit_flag:
                    st, result = api.call("POST", f"/practice/problems/{pid}/attempts",
                                          {"flag": submit_flag})
                    verdict = result.get("verdict", "") if isinstance(result, dict) else ""
                    row[6] = f"{verdict or 'http' + str(st)}"
                    row[7] = "correct" if verdict == "correct" else "wrong"
                elif not injected:
                    row[8] = "container flag missing"
                else:
                    row[8] = "check flag missing"
            except KeyboardInterrupt:
                raise
            except Exception as exc:
                row[8] = f"error: {exc}"
            finally:
                if not args.keep and iid:
                    api.call("POST", f"/instances/{iid}/stop")
                if row[7] != "correct":
                    failures += 1
                    logs = instance_logs(api, iid)
                    if logs:
                        row[8] = (row[8] + " logs: " + logs)[:500]
                line = "\t".join(row)
                print(f"[{index:02d}/{len(problems)}] {title} http={row[3]} flag={row[4]} "
                      f"check={row[5]} submit={row[6]} {row[7]}", flush=True)
                if out:
                    out.write(line + "\n")
                    out.flush()
    finally:
        if out:
            out.close()
        if bomb:
            os.unlink(bomb)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
