# -*- coding: utf-8 -*-
import json, sys, time, subprocess, tempfile, shutil
sys.path.insert(0, r"D:\\software\\AI\\114514\\tools")
from cdp_shots import CDP, wait_http, CHROME, PORT

BASE = "http://127.0.0.1:8765/prototype/pages/"

PRE = "var $=function(id){return document.getElementById(id);};var sleep=function(ms){return new Promise(function(r){setTimeout(r,ms);});};var vis=function(el){return !!(el&&el.getClientRects().length);};var cnt=function(){return document.querySelectorAll('.sheet-layer.open').length;};"

TESTS = [
 ("01-home links", "01-home.html", """
 (async()=>{var a=[].slice.call(document.querySelectorAll('a[href]'));var has=function(s){return a.some(function(x){return x.getAttribute('href').indexOf(s)>=0;});};
 var need=['02-scan.html','04-terminal.html','05-commands.html','07-tasks.html','08-protocol-tools.html','09-logs.html','12-settings.html'];
 var miss=need.filter(function(n){return !has(n);});
 return JSON.stringify({ok:a.length>=10&&miss.length===0,msg:'links='+a.length+' missing='+miss.join(',')});})()
 """),
 ("02-scan filter sheet", "02-scan.html", """
 (async()=>{$('filterSummary');document.querySelector('[data-open-sheet="filter-sheet"]').click();await sleep(350);
 var opened=$('filter-sheet').classList.contains('open');
 $('fName').value='HC-05';$('applyFilter').click();await sleep(450);
 var rows=[].slice.call(document.querySelectorAll('.scan-row'));
 var shown=rows.filter(vis);var rc=$('resultCount').textContent;var sum=$('filterSummary').textContent;
 $('clearFilter').click();await sleep(200);$('applyFilter').click();await sleep(400);
 var shown2=[].slice.call(document.querySelectorAll('.scan-row')).filter(vis).length;
 return JSON.stringify({ok:opened&&shown.length===1&&shown2>shown.length,msg:JSON.stringify({opened,shown:shown.length,shown2,rc,sum,names:shown.map(function(e){return e.getAttribute('data-name');})})});})()
 """),
 ("02-scan empty", "02-scan.html?state=empty", """
 (async()=>{await sleep(300);var e=$('stateEmpty');return JSON.stringify({ok:vis(e),msg:'stateEmpty visible='+vis(e)+' cls='+(e?e.className:'-')});})()
 """),
 ("03-connect ble switch", "03-connect.html", """
 (async()=>{var bleBefore=!$('panelBle').classList.contains('hide');
 document.querySelector('#typeSeg button[data-type="ble"]').click();await sleep(250);
 var svc=$('bleService')?$('bleService').value:'';var bleVis=!$('panelBle').classList.contains('hide');var sppHide=$('panelSpp').classList.contains('hide');
 document.querySelector('#typeSeg button[data-type="spp"]').click();await sleep(200);
 var sppBack=!$('panelSpp').classList.contains('hide');
 return JSON.stringify({ok:!bleBefore&&bleVis&&sppHide&&sppBack&&/6E40/i.test(svc),msg:JSON.stringify({svc:svc,bleVis:bleVis,bleBefore:bleBefore})});})()
 """),
 ("03-connect connecting", "03-connect.html?state=connecting", """
 (async()=>{await sleep(300);var b=$('connectingBox');return JSON.stringify({ok:vis(b),msg:'connectingBox visible='+vis(b)+' cls='+(b?b.className:'-')});})()
 """),
 ("03-connect pair notice", "03-connect.html?pair=1", """
 (async()=>{await sleep(250);var b=$('pairNotice');return JSON.stringify({ok:vis(b),msg:'pairNotice visible='+vis(b)});})()
 """),
 ("04 terminal preview+send", "04-terminal.html", """
 (async()=>{var before=parseInt($('logCount').textContent.replace(/[^0-9]/g,''));
 document.querySelector('.qcmd[data-cmd="startPump"]').click();await sleep(420);
 var opened=$('preview-sheet').classList.contains('open');
 $('pvSendBtn').click();await sleep(1100);
 var closed=!$('preview-sheet').classList.contains('open');
 var after=parseInt($('logCount').textContent.replace(/[^0-9]/g,''));
 return JSON.stringify({ok:opened&&closed&&after>before,msg:JSON.stringify({opened,closed,before,after,count:$('logCount').textContent})});})()
 """),
 ("04 terminal high-risk hold", "04-terminal.html", """
 (async()=>{var before=parseInt($('logCount').textContent.replace(/[^0-9]/g,''));
 document.querySelector('.qcmd[data-cmd="zeroCal"]').click();await sleep(420);
 var opened=$('high-risk-sheet').classList.contains('open');
 $('hrHold').dispatchEvent(new PointerEvent('pointerdown',{bubbles:true,cancelable:true}));
 await sleep(900);var stillOpen=$('high-risk-sheet').classList.contains('open');
 await sleep(950);var closed=!$('high-risk-sheet').classList.contains('open');
 await sleep(600);var after=parseInt($('logCount').textContent.replace(/[^0-9]/g,''));
 return JSON.stringify({ok:opened&&closed&&after>before,msg:JSON.stringify({opened,stillOpenAt900ms:stillOpen,closed,before,after})});})()
 """),
 ("04 terminal input validation+send", "04-terminal.html", """
 (async()=>{var inp=$('cmdInput');inp.value='ZZ';inp.dispatchEvent(new Event('input',{bubbles:true}));await sleep(250);
 var dis1=$('sendBtn').disabled;var h1=$('inputHint').textContent+'|'+$('byteHint').textContent;
 inp.value='01 03 00 00 00 02';inp.dispatchEvent(new Event('input',{bubbles:true}));await sleep(250);
 var dis2=$('sendBtn').disabled;var h2=$('byteHint').textContent+'|'+$('inputHint').textContent;
 var before=parseInt($('logCount').textContent.replace(/[^0-9]/g,''));
 $('sendBtn').click();await sleep(1100);
 var after=parseInt($('logCount').textContent.replace(/[^0-9]/g,''));
 return JSON.stringify({ok:dis1&&!dis2&&after>before&&/8/.test(h2),msg:JSON.stringify({dis1,dis2,h1:(h1||'').slice(0,60),h2:h2.slice(0,60),before,after})});})()
 """),
 ("04 terminal clear dialog", "04-terminal.html", """
 (async()=>{document.querySelector('[data-open-sheet="clear-dialog"]').click();await sleep(350);
 var opened=$('clear-dialog').classList.contains('open');$('confirmClearBtn').click();await sleep(350);
 var closed=!$('clear-dialog').classList.contains('open');var txt=$('termLog').textContent;
 return JSON.stringify({ok:opened&&closed&&txt.indexOf('当前显示已清空')>=0,msg:JSON.stringify({opened,closed,clearTxt:txt.slice(0,40)})});})()
 """),
 ("04 terminal estop hold", "04-terminal.html", """
 (async()=>{document.querySelector('[data-open-sheet="estop-sheet"]').click();await sleep(350);
 var opened=$('estop-sheet').classList.contains('open');
 $('estopHold').dispatchEvent(new PointerEvent('pointerdown',{bubbles:true,cancelable:true}));
 await sleep(1850);var closed=!$('estop-sheet').classList.contains('open');
 await sleep(300);var hasEstop=$('termLog').textContent.indexOf('急停')>=0;
 return JSON.stringify({ok:opened&&closed&&hasEstop,msg:JSON.stringify({opened,closed,hasEstop})});})()
 """),
 ("05 commands filter+menu", "05-commands.html", """
 (async()=>{var chips=document.querySelectorAll('#groupFilter button');chips[2].click();await sleep(300);
 var visCards=[].slice.call(document.querySelectorAll('.cmd-card')).filter(vis).length;
 document.querySelector('[data-menu="zeroCal"]').click();await sleep(350);
 var menuOpen=$('menu-sheet').classList.contains('open');
 var title=$('menuTitle')?$('menuTitle').textContent:'';
 var del=$('menu-sheet').querySelector('[data-open-sheet="delete-dialog"]');
 if(del){del.click();await sleep(350);}
 var delOpen=$('delete-dialog')?$('delete-dialog').classList.contains('open'):null;
 return JSON.stringify({ok:visCards===1&&menuOpen&&title.indexOf('零点校准')>=0&&delOpen===true,msg:JSON.stringify({visCards,menuOpen,title,delOpen})});})()
 """),
 ("06 command edit live preview", "06-command-edit.html", """
 (async()=>{var before=$('liveFrame').textContent;var c0=$('pvCount').textContent;
 var hi=$('hexInput');hi.value='01 06 00 0A 00 02';hi.dispatchEvent(new Event('input',{bubbles:true}));await sleep(300);
 var after=$('liveFrame').textContent;var c1=$('pvCount').textContent;
 return JSON.stringify({ok:before!==after&&/02/.test(after)&&/08|8/.test(c1),msg:JSON.stringify({before:before.slice(0,40),after:after.slice(0,40),c0,c1})});})()
 """),
 ("07 tasks start/stop", "07-tasks.html", """
 (async()=>{var b=$('taskActionBtn');var t0=b.textContent.trim();b.click();await sleep(1500);
 var t1=b.textContent.trim();var r1=document.querySelector('.run-card')?vis(document.querySelector('.run-card')):null;
 b.click();await sleep(400);var t2=b.textContent.trim();
 return JSON.stringify({ok:/开始/.test(t0)&&/停止/.test(t1)&&/开始/.test(t2),msg:JSON.stringify({t0:t0,t1:t1,t2:t2})});})()
 """),
 ("08 protocol crc live calc", "08-protocol-tools.html", """
 (async()=>{var i=$('csInput');var t0=document.body.textContent.indexOf('C4 0B')>=0;
 i.value='01 06 00 0A 00 01';i.dispatchEvent(new Event('input',{bubbles:true}));await sleep(350);
 var txt=document.body.textContent;var t1=txt.indexOf('68 08')>=0;var hint=$('csInputHint').textContent;
 return JSON.stringify({ok:t1&&/6 字节/.test(hint),msg:JSON.stringify({t0,t1,hint})});})()
 """),
 ("08 protocol modbus fn06", "08-protocol-tools.html?tab=modbus&fn=06", """
 (async()=>{await sleep(300);var act=document.querySelector('#mbFnGroup button.active');var sendVisible=vis($('mbSendBtn'));
 return JSON.stringify({ok:!!act&&act.getAttribute('data-value')==='06'&&sendVisible,msg:'active='+(act?act.textContent.trim():'-')+' sendVisible='+sendVisible});})()
 """),
 ("10 session export format switch", "10-session-detail.html", """
 (async()=>{document.querySelector('[data-open-sheet="export-sheet"]').click();await sleep(400);
 var opened=$('export-sheet').classList.contains('open');var p0=$('exportPreview').textContent;
 document.querySelector('[data-format="csv"]').click();await sleep(300);var p1=$('exportPreview').textContent;
 document.querySelector('[data-format="txt"]').click();await sleep(300);var p2=$('exportPreview').textContent;
 return JSON.stringify({ok:opened&&p0!==p1&&p1!==p2&&/schema/.test(p0)&&!/schema/.test(p1),msg:JSON.stringify({opened,j0:p0.slice(0,50),j1:p1.slice(0,50),j2:p2.slice(0,50)})});})()
 """),
 ("10 session log search", "10-session-detail.html", """
 (async()=>{var all=[].slice.call(document.querySelectorAll('.log-item')).filter(vis).length;
 $('detailSearch').value='异常';$('detailSearch').dispatchEvent(new Event('input',{bubbles:true}));await sleep(300);
 var f=[].slice.call(document.querySelectorAll('.log-item')).filter(vis).length;
 return JSON.stringify({ok:all>1&&f>=1&&f<all,msg:JSON.stringify({all,filtered:f})});})()
 """),
 ("11 profile picker", "11-device-profile.html?picker=protocol", """
 (async()=>{await sleep(300);var opened=$('picker-sheet').classList.contains('open');
 var before=document.querySelector('[data-picker="protocol"] .row-value').textContent;
 var opts=[].slice.call(document.querySelectorAll('#pickerBody [data-pick]'));
 var target=opts[0];var txt=target?target.textContent.slice(0,20):'';
 if(target)target.click();await sleep(400);
 var closed=!$('picker-sheet').classList.contains('open');var after=document.querySelector('[data-picker="protocol"] .row-value').textContent;
 return JSON.stringify({ok:opened&&closed&&after!==before,msg:JSON.stringify({opened,closed,before,after,opt:txt})});})()
 """),
 ("12 settings picker crc", "12-settings.html?picker=crc", """
 (async()=>{await sleep(300);var opened=$('picker-sheet').classList.contains('open');
 var opts=[].slice.call(document.querySelectorAll('#pickerBody [data-pick]'));var before=document.querySelector('[data-picker="crc"] .row-value');
 var btxt=before?before.textContent:'-';
 var target=opts[2]||opts[0];var txt=target?target.textContent.trim().slice(0,16):'';
 if(target)target.click();await sleep(400);
 var closed=!$('picker-sheet').classList.contains('open');var after=document.querySelector('[data-picker="crc"] .row-value');var atxt=after?after.textContent:'-';
 return JSON.stringify({ok:opened&&closed&&atxt!==btxt,msg:JSON.stringify({opened,closed,btxt:btxt.slice(0,20),atxt:atxt.slice(0,20),opt:txt})});})()
 """),
 ("09 logs search", "09-logs.html", """
 (async()=>{var sel='a[href*="10-session-detail"]';var all=[].slice.call(document.querySelectorAll(sel));var a0=all.filter(vis).length;
 var s=$('sessionSearch');if(!s)return JSON.stringify({ok:false,msg:'no sessionSearch'});
 s.value='加药';s.dispatchEvent(new Event('input',{bubbles:true}));await sleep(350);
 var a1=[].slice.call(document.querySelectorAll(sel)).filter(vis).length;
 return JSON.stringify({ok:a0>1&&a1<a0&&a1>=1,msg:JSON.stringify({all:a0,filtered:a1})});})()
 """),
 ("04 terminal history refill", "04-terminal.html", """
 (async()=>{document.querySelector('[data-open-sheet="history-sheet"]').click();await sleep(380);
 var opened=$('history-sheet').classList.contains('open');
 var rows=[].slice.call(document.querySelectorAll('#historyList [data-hist]'));var n=rows.length;
 var target=rows.filter(function(r){return r.textContent.indexOf('读取浊度')>=0;})[0];
 if(target)target.click();await sleep(450);
 var closed=!$('history-sheet').classList.contains('open');
 var val=$('cmdInput').value;var hint=$('byteHint').textContent;
 return JSON.stringify({ok:opened&&closed&&n>=6&&val==='01 04 00 00 00 02'&&/10|8/.test(hint),msg:JSON.stringify({opened,closed,n,val,hint})});})()
 """),
 ("04 terminal cooldown block", "04-terminal.html", """
 (async()=>{var inp=$('cmdInput');inp.value='01 03 00 00 00 02';inp.dispatchEvent(new Event('input',{bubbles:true}));await sleep(200);
 var c0=document.querySelectorAll('#termLog .log-item').length;
 $('sendBtn').click();await sleep(180);
 var c1=document.querySelectorAll('#termLog .log-item').length;
 $('sendBtn').click();await sleep(200);
 var c2=document.querySelectorAll('#termLog .log-item').length;
 var toastTxt=document.querySelector('.toast').textContent;
 await sleep(900);$('sendBtn').click();await sleep(350);
 var c3=document.querySelectorAll('#termLog .log-item').length;
 return JSON.stringify({ok:c1>c0&&c2===c1&&c3>c2&&/冷却/.test(toastTxt),msg:JSON.stringify({c0,c1,c2,c3,toastTxt})});})()
 """),
 ("04 terminal hex case toggle", "04-terminal.html", """
 (async()=>{var before=$('sendSummary').textContent;
 document.querySelector('[data-open-sheet="send-settings-sheet"]').click();await sleep(350);
 document.querySelector('#caseGroup button[data-value="lower"]').click();await sleep(250);
 var after=$('sendSummary').textContent;
 document.querySelector('#send-settings-sheet [data-close-sheet]').click();await sleep(350);
 var inp=$('cmdInput');inp.value='01 06 00 0A 00 01';inp.dispatchEvent(new Event('input',{bubbles:true}));await sleep(250);
 $('sendBtn').click();await sleep(250);
 var items=document.querySelectorAll('#termLog .log-item.tx');var last=items[items.length-1].querySelector('.log-hex').textContent.trim();
 return JSON.stringify({ok:/大写/.test(before)&&/小写/.test(after)&&last.indexOf('0a')>=0&&last.indexOf('0A')<0,msg:JSON.stringify({before,after,last})});})()
 """)
]

profile = tempfile.mkdtemp(prefix="mcode-smoke-")
proc = subprocess.Popen([CHROME, "--headless=new", "--disable-gpu", "--remote-debugging-port=" + str(PORT), "--user-data-dir=" + profile, "about:blank"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
passed = 0; failed = []
try:
    wait_http("http://127.0.0.1:%d/json/version" % PORT)
    tabs = wait_http("http://127.0.0.1:%d/json/list" % PORT)
    page = next(t for t in tabs if t.get("type") == "page")
    cdp = CDP(page["webSocketDebuggerUrl"])
    cdp.call("Page.enable"); cdp.call("Runtime.enable"); cdp.call("Log.enable")
    cdp.call("Emulation.setDeviceMetricsOverride", width=390, height=844, deviceScaleFactor=1, mobile=True)
    for name, url, js in TESTS:
        cdp.call("Page.navigate", url=BASE + url)
        end = time.time() + 10; ready = False
        while time.time() < end:
            try:
                if cdp.eval("document.readyState") == "complete": ready = True; break
            except Exception: pass
            time.sleep(0.12)
        time.sleep(0.45)
        try:
            res = cdp.eval("(async()=>{" + PRE + "return await (" + js.strip() + ");})()")
            d = json.loads(res)
            ok = bool(d.get("ok")); msg = d.get("msg", "")
        except Exception as e:
            ok = False; msg = "EXC " + str(e)[:220]
        if ok: passed += 1; print("PASS | " + name + " | " + str(msg)[:160])
        else: failed.append(name); print("FAIL | " + name + " | " + str(msg)[:260])
        cdp.events.clear()
finally:
    try: proc.terminate(); proc.wait(timeout=5)
    except Exception: proc.kill()
    shutil.rmtree(profile, ignore_errors=True)
print("SUMMARY pass=%d fail=%d" % (passed, len(failed)))
if failed: print("FAILED: " + ", ".join(failed))
