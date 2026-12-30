# -*- coding: utf-8 -*-
import json, sys, time, subprocess, tempfile, shutil, urllib.request
sys.path.insert(0, r"D:\\software\\AI\\114514\\tools")
from cdp_shots import CDP, wait_http, CHROME, PORT

url = sys.argv[1]
profile = tempfile.mkdtemp(prefix="mcode-dbg-")
proc = subprocess.Popen([CHROME, "--headless=new", "--disable-gpu", "--remote-debugging-port=" + str(PORT), "--user-data-dir=" + profile, "about:blank"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
try:
    wait_http("http://127.0.0.1:%d/json/version" % PORT)
    tabs = wait_http("http://127.0.0.1:%d/json/list" % PORT)
    page = next(t for t in tabs if t.get("type") == "page")
    cdp = CDP(page["webSocketDebuggerUrl"])
    cdp.call("Page.enable"); cdp.call("Runtime.enable"); cdp.call("Log.enable")
    cdp.call("Emulation.setDeviceMetricsOverride", width=390, height=844, deviceScaleFactor=1, mobile=True)
    cdp.call("Page.navigate", url=url)
    time.sleep(1.5)
    out = cdp.eval("JSON.stringify({open: [...document.querySelectorAll('.sheet-layer.open')].map(function(e){return e.id;}), all: [...document.querySelectorAll('.sheet-layer')].map(function(e){return e.id+':'+e.getAttribute('aria-hidden');})})")
    print("STATE:", out)
    for ev in cdp.events:
        m = ev.get("method")
        if m == "Runtime.exceptionThrown":
            print("EXC:", json.dumps(ev["params"]["exceptionDetails"], ensure_ascii=False)[:800])
        elif m == "Log.entryAdded":
            e = ev["params"]["entry"]
            print("LOG:", e.get("level"), e.get("text")[:300])
finally:
    try: proc.terminate(); proc.wait(timeout=5)
    except Exception: proc.kill()
    shutil.rmtree(profile, ignore_errors=True)
