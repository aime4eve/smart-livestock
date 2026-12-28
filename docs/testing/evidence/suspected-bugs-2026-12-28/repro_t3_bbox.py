import json, ssl, urllib.request
from playwright.sync_api import sync_playwright

BASE = "https://172.22.1.123:18443"
ctx = ssl.create_default_context(); ctx.check_hostname = False; ctx.verify_mode = ssl.CERT_NONE
req = urllib.request.Request(BASE + "/api/v1/auth/login",
    data=json.dumps({"identifier": "+8613800138000", "password": "123"}).encode(),
    headers={"Content-Type": "application/json"})
with urllib.request.urlopen(req, context=ctx) as r:
    d = json.load(r)["data"]
token, user = d["accessToken"], d["user"]

with sync_playwright() as p:
    b = p.chromium.launch(headless=True)
    c = b.new_context(ignore_https_errors=True, viewport={"width": 1440, "height": 900},
                      locale="zh-CN", timezone_id="Asia/Shanghai")
    page = c.new_page()
    page.goto(BASE + "/login", wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(2000)
    page.evaluate("""([t,u]) => {
      localStorage.setItem('flutter.access_token', JSON.stringify(t));
      localStorage.setItem('flutter.user_info', JSON.stringify(u));
      localStorage.setItem('flutter.active_farm_id', JSON.stringify('1'));
    }""", [token, json.dumps(user)])
    page.goto(BASE + "/ranch", wait_until="domcontentloaded", timeout=60000)
    page.wait_for_timeout(12000)
    info = page.evaluate("""() => {
        const out = {vw: innerWidth, vh: innerHeight, markers: [], fenceChips: [], tabs: []};
        const codes = ['木子-b98e','木子-64f9','胡-fba38','固26572','胡-fb9fb','固fb992'];
        for (const el of document.querySelectorAll('flt-semantics')) {
            const t = (el.getAttribute('aria-label')||'') + '|' + (el.innerText||'');
            const r = el.getBoundingClientRect();
            for (const cd of codes) if (t.includes(cd) && r.width <= 80 && r.height <= 80) {
                out.markers.push({code: cd, top: Math.round(r.top), left: Math.round(r.left),
                                  w: Math.round(r.width), h: Math.round(r.height),
                                  label: (el.getAttribute('aria-label')||'').slice(0,40)});
            }
            for (const f of ['1228新增区域','高速旁边安全预警']) if (t.includes(f) && r.width <= 300) {
                out.fenceChips.push({fence: f, top: Math.round(r.top), left: Math.round(r.left),
                                     w: Math.round(r.width), h: Math.round(r.height)});
            }
            for (const tab of ['概览','围栏','告警']) if ((el.getAttribute('aria-label')||'')===tab && r.height <= 120) {
                out.tabs.push({tab, top: Math.round(r.top), left: Math.round(r.left),
                               w: Math.round(r.width), h: Math.round(r.height)});
            }
        }
        return out;
    }""")
    print(json.dumps(info, ensure_ascii=False, indent=1))
    b.close()
