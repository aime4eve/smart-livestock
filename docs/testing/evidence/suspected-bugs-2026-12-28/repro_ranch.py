import json, ssl, urllib.request, time, sys
from playwright.sync_api import sync_playwright

BASE = "https://172.22.1.123:18443"
ctx_ssl = ssl.create_default_context()
ctx_ssl.check_hostname = False
ctx_ssl.verify_mode = ssl.CERT_NONE

req = urllib.request.Request(
    BASE + "/api/v1/auth/login",
    data=json.dumps({"identifier": "+8613800138000", "password": "123"}).encode(),
    headers={"Content-Type": "application/json"},
)
with urllib.request.urlopen(req, context=ctx_ssl) as r:
    body = json.load(r)
data = body["data"]
token = data["accessToken"]
user = data["user"]
print("login ok, token len", len(token))

t0 = time.time()
net = []

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(
        ignore_https_errors=True,
        viewport={"width": 1440, "height": 900},
        locale="zh-CN",
        timezone_id="Asia/Shanghai",
    )
    page = context.new_page()
    page.on("console", lambda m: print("[console]", m.type, m.text[:300], flush=True))
    page.on("pageerror", lambda e: print("[pageerror]", str(e)[:300], flush=True))

    def on_response(resp):
        url = resp.url
        if "/signals" in url or "/livestock" in url and "/overview" in url:
            try:
                txt = resp.text()
            except Exception as e:
                txt = f"<err {e}>"
            summary = ""
            try:
                j = json.loads(txt)
                d = j.get("data") or {}
                if isinstance(d, dict):
                    summary = "keys=%s" % sorted(d.keys())
                    for k in ("cursor", "changed", "statusChanged", "positionChanged"):
                        if k in d:
                            summary += f" {k}={d[k]}"
                    for k in ("livestockSignals", "positionUpdates", "items", "fences", "livestockMarkers"):
                        if k in d and isinstance(d[k], list):
                            summary += f" {k}=len{len(d[k])}"
                else:
                    summary = txt[:150]
            except Exception:
                summary = txt[:200]
            net.append((round(time.time() - t0, 1), resp.status, url, summary))
            print(f"[net {round(time.time()-t0,1)}s] {resp.status} {url} :: {summary}", flush=True)

    page.on("response", on_response)

    page.goto(BASE + "/login", wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(2000)
    page.evaluate(
        """([token, userInfo]) => {
            localStorage.setItem('flutter.access_token', JSON.stringify(token));
            localStorage.setItem('flutter.user_info', JSON.stringify(userInfo));
            localStorage.setItem('flutter.active_farm_id', JSON.stringify('1'));
        }""",
        [token, json.dumps(user)],
    )
    print("storage seeded", flush=True)
    page.goto(BASE + "/ranch", wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(15000)

    # semantics dump
    sem = page.evaluate(
        """() => Array.from(document.querySelectorAll('flt-semantics')).map(e => (e.getAttribute('aria-label')||'') + ' ' + (e.innerText||'')).filter(s => s.trim()).slice(0, 200)"""
    )
    print("SEMANTICS_COUNT", len(sem), flush=True)
    for s in sem:
        print("  SEM:", s.replace("\n", " ")[:160], flush=True)

    page.screenshot(path="/tmp/ranch_repro.png")
    page.goto(BASE + "/ranch", wait_until="domcontentloaded", timeout=60000)  # reload
    page.wait_for_timeout(12000)
    page.screenshot(path="/tmp/ranch_repro2.png")
    browser.close()

print("NET SUMMARY:")
for row in net:
    print(row)
