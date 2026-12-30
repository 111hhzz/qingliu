#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""Render local prototype pages through Chrome DevTools Protocol at exact CSS viewports."""
import argparse, base64, json, os, shutil, subprocess, sys, tempfile, time, urllib.request
import websocket

CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
PORT = 9333

def wait_http(url, timeout=15):
    end = time.time() + timeout
    while time.time() < end:
        try:
            with urllib.request.urlopen(url, timeout=2) as r:
                return json.loads(r.read().decode("utf-8"))
        except Exception:
            time.sleep(0.25)
    raise RuntimeError("Chrome devtools not ready: " + url)

class CDP:
    def __init__(self, ws_url):
        self.ws = websocket.create_connection(ws_url, timeout=20, suppress_origin=True)
        self.i = 0
        self.events = []
    def call(self, method, **params):
        self.i += 1
        my = self.i
        self.ws.send(json.dumps({"id": my, "method": method, "params": params}))
        while True:
            msg = json.loads(self.ws.recv())
            if msg.get("id") == my:
                if "error" in msg:
                    raise RuntimeError(method + ": " + json.dumps(msg["error"]))
                return msg.get("result", {})
            else:
                self.events.append(msg)
    def eval(self, expression, await_promise=True):
        r = self.call("Runtime.evaluate", expression=expression, returnByValue=True, awaitPromise=await_promise)
        if "exceptionDetails" in r:
            raise RuntimeError("JS exception: " + json.dumps(r["exceptionDetails"], ensure_ascii=False)[:500])
        return r.get("result", {}).get("value")

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--spec", required=True, help="JSON file with shots list")
    ap.add_argument("--out", required=True)
    args = ap.parse_args()
    with open(args.spec, "r", encoding="utf-8") as f:
        shots = json.load(f)
    profile = tempfile.mkdtemp(prefix="mcode-cdp-")
    proc = subprocess.Popen([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--no-first-run",
                             "--no-default-browser-check", "--remote-debugging-port=" + str(PORT),
                             "--user-data-dir=" + profile, "about:blank"],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    report = []
    try:
        ver = wait_http("http://127.0.0.1:%d/json/version" % PORT)
        tabs = wait_http("http://127.0.0.1:%d/json/list" % PORT)
        page = next(t for t in tabs if t.get("type") == "page")
        cdp = CDP(page["webSocketDebuggerUrl"])
        cdp.call("Page.enable"); cdp.call("Runtime.enable"); cdp.call("Log.enable")
        os.makedirs(args.out, exist_ok=True)
        for s in shots:
            name = s["name"]; width = int(s.get("width", 390)); height = int(s.get("height", 844))
            mobile = bool(s.get("mobile", True))
            cdp.call("Emulation.setDeviceMetricsOverride", width=width, height=height, deviceScaleFactor=float(s.get("dsf", 1)), mobile=mobile)
            cdp.call("Page.navigate", url=s["url"])
            # wait readyState complete
            end = time.time() + 12
            ready = False
            while time.time() < end:
                try:
                    if cdp.eval("document.readyState") == "complete":
                        ready = True; break
                except Exception:
                    pass
                time.sleep(0.15)
            time.sleep(float(s.get("wait", 0.55)))
            if s.get("js"):
                try:
                    cdp.eval(s["js"])
                    time.sleep(0.25)
                except Exception as e:
                    report.append({"name": name, "js_error": str(e)[:300]})
            # diagnostics
            diag = cdp.eval("""(() => {
              const vw = window.innerWidth, vh = window.innerHeight;
              const bad = [];
              document.querySelectorAll('body *').forEach(el => {
                const cs = getComputedStyle(el);
                if (cs.display === 'none' || cs.visibility === 'hidden' || parseFloat(cs.opacity) === 0) return;
                const r = el.getBoundingClientRect();
                if (r.width === 0 || r.height === 0) return;
                // ignore elements inside horizontally scrollable containers
                let p = el.parentElement, inScroller = false;
                while (p) { const ps = getComputedStyle(p); if (/(auto|scroll|hidden)/.test(ps.overflowX) && p !== document.body && p !== document.documentElement) { inScroller = true; break; } p = p.parentElement; }
                if (inScroller) return;
                if (r.right > vw + 1.5 || r.left < -1.5) bad.push((el.className && typeof el.className === 'string' ? el.tagName + '.' + el.className.split(' ').slice(0,2).join('.') : el.tagName) + ' [' + Math.round(r.left) + ',' + Math.round(r.right) + ']');
              });
              const app = document.querySelector('.app'); const log = document.querySelector('#termLog');
              return { vw, vh, docW: document.documentElement.scrollWidth, bodyW: document.body.scrollWidth, overflow: bad.slice(0, 12),
                       appScroll: app ? { sh: app.scrollHeight, ch: app.clientHeight } : null,
                       logScroll: log ? { sh: log.scrollHeight, ch: log.clientHeight, top: log.scrollTop } : null };
            })()""")
            shot = cdp.call("Page.captureScreenshot", format="png", captureBeyondViewport=bool(s.get("full", False)))
            path = os.path.join(args.out, name + ".png")
            with open(path, "wb") as f:
                f.write(base64.b64decode(shot["data"]))
            diag["name"] = name; diag["file"] = path; diag["ready"] = ready
            # console errors since last shot
            errs = []
            for ev in cdp.events:
                if ev.get("method") == "Runtime.exceptionThrown":
                    d = ev["params"].get("exceptionDetails", {})
                    errs.append((d.get("text") or "") + " " + str((d.get("exception") or {}).get("description", ""))[:200])
                elif ev.get("method") == "Log.entryAdded" and ev["params"].get("entry", {}).get("level") == "error":
                    errs.append(ev["params"]["entry"].get("text", "")[:200])
            cdp.events.clear()
            diag["errors"] = errs[:5]
            report.append(diag)
            print(json.dumps(diag, ensure_ascii=False))
    finally:
        try: proc.terminate(); proc.wait(timeout=5)
        except Exception: proc.kill()
        shutil.rmtree(profile, ignore_errors=True)

if __name__ == "__main__":
    main()
