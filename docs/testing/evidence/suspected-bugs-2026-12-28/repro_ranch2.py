import json, ssl, urllib.request, time
from playwright.sync_api import sync_playwright

BASE = "https://172.22.1.123:18443"
ctx_ssl = ssl.create_default_context(); ctx_ssl.check_hostname = False; ctx_ssl.verify_mode = ssl.CERT_NONE
req = urllib.request.Request(BASE + "/api/v1/auth/login", data=json.dumps({"identifier": "+8613800138000", "password": "123"}).encode(), headers={"Content-Type": "application/json"})
with urllib.request.urlopen(req, context=ctx_ssl) as r:
    data = json.load(r)["data"]
token = data["accessToken"]; user = data["user"]

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(ignore_https_errors=True, viewport={"width": 1440, "height": 900}, locale="zh-CN", timezone_id="Asia/Shanghai")
    page = context.new_page()
    page.on("console", lambda m: print("[console]", m.type, m.text[:300], flush=True))
    page.on("pageerror", lambda e: print("[pageerror]", str(e)[:300], flush=True))
    page.goto(BASE + "/login", wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(1500)
    page.evaluate("""([token, userInfo]) => {
        localStorage.setItem('flutter.access_token', JSON.stringify(token));
        localStorage.setItem('flutter.user_info', JSON.stringify(userInfo));
        localStorage.setItem('flutter.active_farm_id', JSON.stringify('1'));
    }""", [token, json.dumps(user)])
    page.goto(BASE + "/ranch", wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(10000)

    allsem = page.evaluate("""() => Array.from(document.querySelectorAll('flt-semantics')).map(e => (e.getAttribute('aria-label')||'') + '|' + (e.innerText||'')).join('\\n')""")
    print("HAS fba38:40f:", 'fba38' in allsem, "| fb9fb:", 'fb9fb' in allsem, "| b98e:", 'b98e' in allsem, "| 64f9:", '64f9' in allsem, "| 26572:", '26572' in allsem, "| fb992:", 'fb992' in allsem)
    print("HAS 木子:", '木子' in allsem, "| 固:", '固' in allsem)
    # count semantics nodes containing 牲畜 labels? print snippets
    for line in allsem.split('\n'):
        if any(k in line for k in ('木子', '固f', '固2', 'fba38', 'fb9fb', 'b98e', '64f9', '26572', 'fb992')):
            print("HIT:", line[:200])

    # zoom out over the map
    page.mouse.move(700, 250)
    for _ in range(4):
        page.mouse.wheel(0, 300)
        page.wait_for_timeout(400)
    page.wait_for_timeout(2000)
    page.screenshot(path="/tmp/ranch_zoomout.png")
    print("zoomed out")
    allsem = page.evaluate("""() => Array.from(document.querySelectorAll('flt-semantics')).map(e => (e.getAttribute('aria-label')||'') + '|' + (e.innerText||'')).join('\\n')""")
    for line in allsem.split('\n'):
        if any(k in line for k in ('木子', '固f', '固2', 'fba38', 'fb9fb', 'b98e', '64f9', '26572', 'fb992')):
            print("HIT2:", line[:200])
    browser.close()
