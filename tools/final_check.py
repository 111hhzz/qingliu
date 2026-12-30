
import os, re, urllib.request
root = r"D:\software\AI\114514"
html = open(os.path.join(root, "prototype", "index.html"), encoding="utf-8").read()
# referenced pages & screenshots
pages = sorted(set(re.findall(r"file:'([^']+\.html)'", html)))
pngs = sorted(set(re.findall(r"png:'([^']+\.png)'", html)))
missing_pages = [p for p in pages if not os.path.exists(os.path.join(root, "prototype", "pages", p))]
missing_pngs = [p for p in pngs if not os.path.exists(os.path.join(root, "prototype", p))]
print("pages referenced:", len(pages), "missing:", missing_pages)
print("state pngs referenced:", len(pngs), "missing:", missing_pngs)
# docs referenced from README and board footer
need_docs = ["01-调研补充与技术选型.md","02-架构与详细设计.md","03-页面清单与需求追踪.md","04-原型使用与验证记录.md"]
print("docs missing:", [d for d in need_docs if not os.path.exists(os.path.join(root, "docs", d))])
for u in ["http://127.0.0.1:8765/index.html","http://127.0.0.1:8765/prototype/index.html","http://127.0.0.1:8765/prototype/pages/04-terminal.html","http://127.0.0.1:8765/screenshots/board/board-desktop.png"]:
    try:
        code = urllib.request.urlopen(u, timeout=5).status
    except Exception as e:
        code = "ERR " + str(e)[:60]
    print(u, "->", code)
# sizes
for f in ["README.md","index.html","prototype/index.html","prototype/assets/proto.css","prototype/assets/proto.js"] + ["docs/"+d for d in need_docs]:
    print(f, os.path.getsize(os.path.join(root, f)), "bytes")
