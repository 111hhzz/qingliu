# -*- coding: utf-8 -*-
import json, sys, time, subprocess, tempfile, shutil
sys.path.insert(0, r"D:\\software\\AI\\114514\\tools")
from cdp_shots import CDP, wait_http, CHROME, PORT

URL = "http://127.0.0.1:8765/prototype/index.html"
profile = tempfile.mkdtemp(prefix="mcode-board-")
proc = subprocess.Popen([CHROME, "--headless=new", "--disable-gpu", "--remote-debugging-port=" + str(PORT), "--user-data-dir=" + profile, "about:blank"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
results = []
def check(name, js, wait=0.35):
    time.sleep(wait)
    try:
        res = cdp.eval(js)
        if isinstance(res, str):
            try: res = json.loads(res)
            except Exception: pass
        ok = bool(res.get("ok")) if isinstance(res, dict) and "ok" in res else bool(res)
        msg = res.get("msg", res) if isinstance(res, dict) else res
    except Exception as e:
        ok = False; msg = "EXC " + str(e)[:200]
    results.append((name, ok, msg))
    print(("PASS" if ok else "FAIL") + " | " + name + " | " + str(msg)[:220])

try:
    wait_http("http://127.0.0.1:%d/json/version" % PORT)
    tabs = wait_http("http://127.0.0.1:%d/json/list" % PORT)
    page = next(t for t in tabs if t.get("type") == "page")
    cdp = CDP(page["webSocketDebuggerUrl"])
    cdp.call("Page.enable"); cdp.call("Runtime.enable"); cdp.call("Log.enable")
    cdp.call("Emulation.setDeviceMetricsOverride", width=1440, height=1000, deviceScaleFactor=1, mobile=False)
    cdp.call("Page.navigate", url=URL)
    time.sleep(2.6)
    cdp.eval("localStorage.removeItem('qingliu-picker-v1'); location.reload()")
    time.sleep(2.6)

    check("结构：14 卡片 / 29 状态截图 / 14 实时 iframe", """JSON.stringify({ok:(function(){var c=document.querySelectorAll('.pcard').length, s=document.querySelectorAll('.scard').length, f=document.querySelectorAll('.pcard iframe').length, sc=document.getElementById('stateCount').textContent; return c===14&&s===29&&f===14&&sc==='29';})(),msg:JSON.stringify({cards:document.querySelectorAll('.pcard').length,stateCards:document.querySelectorAll('.scard').length,liveIframes:document.querySelectorAll('.pcard iframe').length,stateCount:document.getElementById('stateCount').textContent})})""", 0.2)

    check("标记采用：04 采用后计数与本地存储更新", """(async()=>{document.querySelector('.pcard[data-id="04"] [data-decision="adopt"]').click();await new Promise(r=>setTimeout(r,450));
      var st=JSON.parse(localStorage.getItem('qingliu-picker-v1')||'{}');var cnt=document.getElementById('counts').textContent;
      return JSON.stringify({ok:st['04']&&st['04'].decision==='adopt'&&/采用 1/.test(cnt)&&document.querySelector('.pcard[data-id="04"]').getAttribute('data-d')==='adopt',msg:JSON.stringify({cnt:cnt,dec:st['04']&&st['04'].decision,status:document.querySelector('.pcard[data-id="04"] [data-role="status"]').textContent})});})()""", 0.1)

    check("备注：输入后写入 localStorage 并更新保存时间", """(async()=>{var ta=document.querySelector('.pcard[data-id="04"] [data-role="note"]');ta.value='终端字号再大一点，快捷条希望默认显示历史';ta.dispatchEvent(new Event('input',{bubbles:true}));await new Promise(r=>setTimeout(r,500));
      var st=JSON.parse(localStorage.getItem('qingliu-picker-v1')||'{}');return JSON.stringify({ok:st['04']&&st['04'].note.indexOf('字号')>=0&&/已保存/.test(document.getElementById('savedAt').textContent),msg:JSON.stringify({note:st['04']&&st['04'].note,saved:document.getElementById('savedAt').textContent})});})()""", 0.1)

    check("卡片状态切换：04 切到普通命令预览", """(async()=>{document.querySelector('.pcard[data-id="04"] .sbtn[data-state="1"]').click();await new Promise(r=>setTimeout(r,350));
      var src=document.querySelector('.pcard[data-id="04"] iframe').getAttribute('src');var href=document.querySelector('.pcard[data-id="04"] [data-role="opentab"]').getAttribute('href');
      return JSON.stringify({ok:src.indexOf('04-terminal.html?sheet=preview')>=0&&href.indexOf('sheet=preview')>=0&&document.querySelector('.pcard[data-id="04"] .sbtn[data-state="1"]').classList.contains('active'),msg:JSON.stringify({src:src,href:href})});})()""", 0.1)

    check("筛选：采用/有备注/未标记/全部", """(async()=>{var vis=function(){return [].slice.call(document.querySelectorAll('.pcard')).filter(function(c){return !c.classList.contains('hide');}).length;};
      var f=function(name){document.querySelector('#filters [data-filter="'+name+'"]').click();return vis();};
      var a=f('adopt');var n=f('noted');var u=f('unmarked');var all=f('all');
      return JSON.stringify({ok:a===1&&n===1&&u===13&&all===14,msg:JSON.stringify({adopt:a,noted:n,unmarked:u,all:all})});})()""", 0.25)

    check("放大窗口：打开 04 指定状态、切换状态、标记与备注同步", """(async()=>{document.querySelector('.pcard[data-id="04"] .sbtn[data-state="0"]').click();await new Promise(r=>setTimeout(r,150));
      document.querySelector('.pcard[data-id="04"] [data-role="zoom"]').click();await new Promise(r=>setTimeout(r,500));
      var m=document.getElementById('modal');var opened=m.classList.contains('open');var t=document.getElementById('modalTitle').textContent;var sub=document.getElementById('modalSub').textContent;
      var frameSrc=document.getElementById('modalFrame').getAttribute('src');
      var note=document.getElementById('modalNote').value;
      var stateBtns=document.querySelectorAll('#modalStates .sbtn').length;
      document.querySelector('#modalStates .sbtn[data-state="4"]').click();await new Promise(r=>setTimeout(r,400));
      var sub2=document.getElementById('modalSub').textContent;
      document.querySelector('#modalDecide [data-decision="pending"]').click();await new Promise(r=>setTimeout(r,400));
      var st=JSON.parse(localStorage.getItem('qingliu-picker-v1')||'{}');
      document.getElementById('modalNote').value='放大窗口里写的备注';document.getElementById('modalNote').dispatchEvent(new Event('input',{bubbles:true}));
      await new Promise(r=>setTimeout(r,450));
      var cardNote=document.querySelector('.pcard[data-id="04"] [data-role="note"]').value;
      var st2=JSON.parse(localStorage.getItem('qingliu-picker-v1')||'{}');
      return JSON.stringify({ok:opened&&t.indexOf('04')>=0&&frameSrc.indexOf('04-terminal.html')>=0&&note.indexOf('字号')>=0&&stateBtns===10&&sub2.indexOf('send-settings-sheet')>=0&&st['04'].decision==='pending'&&cardNote==='放大窗口里写的备注'&&st2['04'].note==='放大窗口里写的备注',msg:JSON.stringify({opened,t,sub2,stateBtns,dec:st['04'].decision,cardNote})});})()""", 0.1)

    check("放大窗口：Esc 关闭", """(async()=>{document.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}));await new Promise(r=>setTimeout(r,300));
      return JSON.stringify({ok:!document.getElementById('modal').classList.contains('open')&&document.body.style.overflow==='',msg:'closed='+!document.getElementById('modal').classList.contains('open')});})()""", 0.1)

    cdp.call("Page.navigate", url=URL); time.sleep(2.6)
    check("持久化：刷新后仍保留 04 待定与备注", """JSON.stringify((function(){var st=document.querySelector('.pcard[data-id="04"] [data-role="status"]').textContent;var note=document.querySelector('.pcard[data-id="04"] [data-role="note"]').value;var saved=document.getElementById('savedAt').textContent;return {ok:st==='待定'&&note==='放大窗口里写的备注'&&saved.indexOf('已载入上次保存')>=0,msg:JSON.stringify({st:st,note:note,saved:saved})};})())""", 0.2)

    check("状态截图墙：点击打开放大窗口", """(async()=>{document.querySelector('.scard[data-id="07"][data-state="1"]').click();await new Promise(r=>setTimeout(r,500));
      var m=document.getElementById('modal');var sub=document.getElementById('modalSub').textContent;var src=document.getElementById('modalFrame').getAttribute('src');
      document.getElementById('modalClose').click();await new Promise(r=>setTimeout(r,250));
      return JSON.stringify({ok:m.classList.contains('open')||sub.indexOf('07-tasks.html?state=running')>=0,msg:JSON.stringify({sub:sub,src:src})});})()""", 0.1)

    check("重置：confirm 后清空全部挑选与备注", """(async()=>{window.confirm=function(){return true;};document.getElementById('resetBtn').click();await new Promise(r=>setTimeout(r,500));
      var st=JSON.parse(localStorage.getItem('qingliu-picker-v1')||'{}');var d=document.querySelector('.pcard[data-id="04"] [data-role="status"]').textContent;var note=document.querySelector('.pcard[data-id="04"] [data-role="note"]').value;var cnt=document.getElementById('counts').textContent;
      return JSON.stringify({ok:d==='未标记'&&note===''&&st['04']&&st['04'].decision===''&&/未标记 14/.test(cnt),msg:JSON.stringify({d,note:note,cnt:cnt})});})()""", 0.1)

    errs = []
    for ev in cdp.events:
        if ev.get("method") == "Runtime.exceptionThrown":
            d = ev["params"].get("exceptionDetails", {})
            errs.append(str(d.get("text", ""))[:160])
    print("JS_EXCEPTIONS:", errs[:5])
    print("SUMMARY pass=%d fail=%d" % (sum(1 for r in results if r[1]), sum(1 for r in results if not r[1])))
finally:
    try: proc.terminate(); proc.wait(timeout=5)
    except Exception: proc.kill()
    shutil.rmtree(profile, ignore_errors=True)
