// Traceability matrix generator: aggregates REQ (docs/requirements) x TC (testing/test-cases)
import { readFileSync, readdirSync, writeFileSync } from "node:fs";
import { join } from "node:path";
const ROOT = process.cwd();
// Issue-level traceability (security/defect tickets that are not REQ items).
// Keep in sync when tickets open/close, then regenerate:
//   node docs/traceability-matrix.md.gen.mjs
const ISSUES = [
  {
    id: "#51",
    title: "登录接口（/login）请求体 password 字段明文（v1.0.0-b780）",
    kind: "安全 / 误报",
    status: "已关闭（2026-12-07，非缺陷·环境差异）",
    impl: "MR !12：HSTS + Android 禁明文 + 登录限流",
    evidence: "公网 443 实测 TLS 1.3；F12 明文属浏览器应用层数据，非链路明文",
  },
  {
    id: "#81",
    title: "test(18080)/dev(19080) 以纯 HTTP 承载登录，内网明文（#51 遗留）",
    kind: "安全 / 缺陷",
    status: "开放（type::bug，grade::standard）",
    impl: "待实现：443+308 或仅监听回环 + SSH 隧道",
    evidence: "POST http://172.22.1.123:18080/api/v1/auth/login 返回 401 AUTH_INVALID_TOKEN（2026-12-07 实测）",
  },  {
    id: "#88",
    title: "【v1.0.0-b780】牲畜管理按品种名称搜索结果为空",
    kind: "功能 / 缺陷",
    status: "已关闭（2026-12-08）",
    impl: "MR !19：检索复用品种别名表，命中代码列集合",
    evidence: "dev 19080 实测：安格斯/和牛/西门塔尔/利木赞 由 0 变为 19/5/14/13；编号检索与分页无回归",
  },
  {
    id: "#45",
    title: "【v1.0.0-b780】API KEY 启用失败且无提示；平台管理员创建 Key 报错",
    kind: "功能 / 缺陷",
    status: "已关闭（2026-12-11）",
    impl: "MR !29 禁用可逆、吊销终态；!31 创建需显式选租户并给出可读校验；!32/!36 管理页入口与标题收口",
    evidence: "dev 实测：无租户 400 / 未知租户 400 / 合法租户 201；ACTIVE→禁用→DISABLED→启用→ACTIVE；REVOKED 启用 409；后端 8+3 例与前端 9 例全绿；线上 bundle 与干净 master 构建 md5 一致",
  },
  {
    id: "#46",
    title: "【v1.0.0-b780】API KEY 禁用无二次确认、操作无反馈",
    kind: "交互 / 缺陷",
    status: "已关闭（2026-12-10）",
    impl: "MR !26：禁用/删除二次确认、在途锁、成败提示、三态渲染（启用仅 DISABLED 可用）",
    evidence: "dev 截图确认三态与按钮对应正确；api_auth_page_confirm_test 覆盖取消不生效、在途不重复、REVOKED 无按钮",
  },
  {
    id: "#80",
    title: "[REQ-LVS-001] 错误态硬编码中文前缀接 l10n（16 处 / 8 文件）",
    kind: "国际化 / 技术债",
    status: "已关闭（2026-12-11）",
    impl: "MR !38：新增 6 个带参失败键，16 处改走 l10n，并加源码级守卫用例",
    evidence: "grep 实现代码 0 处（仅剩注释）；analyze 0/0；受影响区域回归失败集合与基线一致",
  },
  {
    id: "#83",
    title: "【v1.0.0-b780】设备管理按牲畜性别搜索为空",
    kind: "文案 / 缺陷",
    status: "已关闭（2026-12-11，按裁决不提供性别检索）",
    impl: "MR !39：搜索提示改为「搜索设备编号或 EUI」，搜索无结果用独立空态「未找到匹配的设备」",
    evidence: "dev 产物含新文案、旧文案消失；highfi + devices 测试 12 项通过",
  },
  {
    id: "#99",
    title: "【v1.0.0-b780】牧场页健康管理「全部」点击无响应",
    kind: "交互 / 缺陷",
    status: "已关闭（2026-12-11）",
    impl: "MR !38：「全部 ›」由纯 Text 改为可点控件，跳健康告警工作台",
    evidence: "dev 已部署；与关键告警「查看已处理」同一目的地 /alerts?asset=health",
  },
  {
    id: "#101",
    title: "【v1.0.0-b780】地图牲畜弹层「设备离线」未国际化",
    kind: "国际化 / 缺陷",
    status: "已关闭（2026-12-11）",
    impl: "MR !38：HighfiStatusChip 6 个状态文案改为 l10n",
    evidence: "highfi_status_chip_i18n_test 覆盖 6 个状态英文文案；英文环境显示 Offline",
  },
  {
    id: "#84",
    title: "【v1.0.0-b780】重新进入设备管理仍展示上次筛选结果且无法清除",
    kind: "功能 / 缺陷",
    status: "已关闭（2026-12-08）",
    impl: "MR !24：重建时清空搜索关键字，列表控制器改 autoDispose（对齐 #33 修法）",
    evidence: "test 18080 实测后端无状态（keyword 命中 1 / 不带 keyword 460）；dev 已部署，devices_controller_test 9/9",
  },
  {
    id: "#89",
    title: "【v1.0.0-b780】牲畜管理空态提示误用设备模块文案",
    kind: "文案 / 缺陷",
    status: "已关闭（2026-12-08）",
    impl: "MR !18：新增牲畜空态文案 key 并按搜索态二分支",
    evidence: "dev 19080 实测：无牲畜与搜索无匹配分别显示对应文案；线上 bundle md5 与本地构建一致",
  },
];
const reqFiles = readdirSync(join(ROOT, "docs/requirements")).filter(f => f.startsWith("srs-module-"));
const reqs = new Map();
for (const f of reqFiles) {
  const text = readFileSync(join(ROOT, "docs/requirements", f), "utf8");
  for (const line of text.split("\n")) {
    const m = line.match(/^\| (REQ-[A-Z]+-\d+) \| (.+?) \| (.+?) \| (P\d) \| (.+?) \| (.+?) \|$/);
    if (m) reqs.set(m[1], { id: m[1], title: m[2], source: m[3], pri: m[4], status: m[6], file: f });
  }
}
const tcFiles = readdirSync(join(ROOT, "docs/testing/test-cases")).filter(f => /^tc-(server|app)-.*\.md$/.test(f));
const tcs = [];
const tickRe = /(NIX-\d+|#\d+|!1[0-9][0-9])/g;
for (const f of tcFiles) {
  const text = readFileSync(join(ROOT, "docs/testing/test-cases", f), "utf8");
  for (const line of text.split("\n")) {
    const m = line.match(/^\| (TC-[A-Z]+-\d+) \| (.+?) \| (P\d) \| (.+?) \| \`(.*?)\` \|$/);
    if (m) tcs.push({ tc: m[1], name: m[2], pri: m[3], reqList: m[4].split("、").map(s => s.trim()).filter(s => /^REQ-/.test(s)), src: m[5], file: f });
  }
}
const byReq = new Map();
const unknownReq = new Map();
for (const t of tcs) {
  for (const r of t.reqList.length ? t.reqList : ["__UNMAPPED__"]) {
    if (!reqs.has(r)) { unknownReq.set(r, (unknownReq.get(r) || 0) + 1); }
    if (!byReq.has(r)) byReq.set(r, []);
    byReq.get(r).push(t);
  }
}
let out = [];
out.push("# 追溯矩阵（Traceability Matrix）");
out.push("");
out.push("> 唯一权威源：本文件由 docs/traceability-matrix.md.gen.mjs 生成（node docs/traceability-matrix.md.gen.mjs），基线 2026-12-07。");
out.push("> 需求编号体系：docs/requirements/srs-smart-livestock.md（REQ-<域>-NNN，80 条）+ srs-requirements-debt.md（REQ-DEBT-001~010）。");
out.push("> 用例编号体系：docs/testing/test-cases/（TC-<域>-NNN，2604 条 / 357 文件；域 RCH/IOT/HLT/IDT/CMC/PLT/JRY）。");
out.push("> 映射口径：TC→REQ 为 docs/testing/test-cases 分册的自动映射列（关键词映射，人工校对后升级为定稿口径）。");
out.push("");
out.push("## 一、覆盖统计");
out.push("");
const cov = [...reqs.keys()].map(r => (byReq.get(r) || []).length);
out.push("| 指标 | 值 |");
out.push("|---|---|");
out.push("| REQ 需求条目 | " + reqs.size + " |");
out.push("| 有 TC 覆盖的 REQ | " + cov.filter(n => n > 0).length + " |");
out.push("| 无 TC 覆盖的 REQ | " + cov.filter(n => n === 0).length + "（见 §四） |");
out.push("| TC 用例总数 | " + tcs.length + " |");
out.push("| 映射到 REQ 的 TC 引用 | " + tcs.reduce((a, t) => a + t.reqList.length, 0) + " |");
out.push("| 未映射到任何 REQ 的 TC 引用 | " + (unknownReq.get("__UNMAPPED__") || 0) + " |");
out.push("");
out.push("## 二、REQ ↔ TC 全量映射表");
out.push("");
out.push("TC 编号每 REQ 最多列 20 条，超出以「…共 N 条」汇总，全清单见对应分册。");
out.push("");
out.push("| REQ | 需求摘要 | PRD 章节 / 来源 | 优先级 | 实现状态 | 覆盖 TC 数 | TC 编号（≤20） | 代表测试代码路径 | 工单/PR |");
out.push("|---|---|---|---|---|---|---|---|---|");
for (const [id, r] of reqs) {
  const list = byReq.get(id) || [];
  const prd = [...new Set([...r.source.matchAll(/PRD §[^、|)]*/g)].map(m => m[0]))].join("、") || "—";
  const ticks = [...new Set([...(r.source + " " + r.status).matchAll(/NIX-\d+/g)].map(m => m[0]))].join("、") || "—";
  const tcsTxt = list.length === 0 ? "无" : list.slice(0, 20).map(t => t.tc).join("、") + (list.length > 20 ? " …共 " + list.length + " 条" : "");
  const rep = list.length ? "\`" + list[0].src.split("::")[0] + "\`" : "—";
  const title = r.title.length > 40 ? r.title.slice(0, 38) + "…" : r.title;
  out.push("| " + id + " | " + title + " | " + prd + " | " + r.pri + " | " + r.status + " | " + list.length + " | " + tcsTxt + " | " + rep + " | " + ticks + " |");
}
out.push("");
out.push("## 三、REQ-DEBT ↔ 评审债映射");
out.push("");
out.push("| 需求债 | 摘要 | 状态 |");
out.push("|---|---|---|");
out.push("| REQ-DEBT-001~010 | N_eff 分档阈值、冷启动兜底、I14 时间戳统一、I9 ArchUnit、I11 updated_at、I12 域测试、AlertReadStatusTest mock 债、I13 校验成文、I10 shared 边界（部分）、前端 P2 集合 | 8 未闭环 + 2 部分闭环，详见 [srs-requirements-debt.md](requirements/srs-requirements-debt.md) |");
out.push("");
out.push("## 四、覆盖缺口");
out.push("");
const noTc = [...reqs.values()].filter(r => (byReq.get(r.id) || []).length === 0);
out.push("无 TC 覆盖的 REQ（" + noTc.length + " 条）：");
for (const r of noTc) out.push("- " + r.id + " " + r.title + "（" + r.status + "）");
out.push("");
if (unknownReq.size) {
  out.push("TC 自动映射引用了不存在/未登记的 REQ 编号：");
  for (const [k, v] of unknownReq) out.push("- " + k + "（引用 " + v + " 次）");
  out.push("");
}
out.push("## 五、缺陷 / 安全工单追溯");
out.push("");
out.push("REQ 层以外的安全/缺陷工单（GitLab Issues），随单关闭同步更新生成脚本 ISSUES 数据。");
out.push("");
out.push("| 工单 | 标题 | 类型 | 状态 | 关联实现 | 验证证据 |");
out.push("|---|---|---|---|---|---|");
for (const it of ISSUES) {
  out.push("| [" + it.id + "](http://172.22.1.123/hkt-smart-agentic/l3/smart-livestock/-/issues/" + it.id.slice(1) + ") | " + it.title + " | " + it.kind + " | " + it.status + " | " + it.impl + " | " + it.evidence + " |");
}
out.push("");
out.push("## 六、域级对照（REQ 域 ↔ TC 分册）");
out.push("");
const byFile = new Map();
for (const t of tcs) byFile.set(t.file, (byFile.get(t.file) || 0) + 1);
out.push("| TC 分册 | TC 域 | 用例数 |");
out.push("|---|---|---|");
for (const [f, n] of byFile) out.push("| [test-cases/" + f + "](testing/test-cases/" + f + ") | " + f.replace(/tc-(server|app)-/, "").replace(/\.md/, "") + " | " + n + " |");
out.push("");
out.push("## 七、维护规则");
out.push("");
out.push("1. 新需求合入：先在 docs/requirements/ 登记 REQ-<域>-NNN（四要素齐备），重跑生成脚本刷新本矩阵。");
out.push("2. 新用例合入：docs/testing/test-cases/ 分册登记 TC-<域>-NNN 并填 REQ 映射列；生成脚本重跑后矩阵同步。");
out.push("3. REQ 实现/废弃状态变化：改 SRS 模块文件状态列，不改本矩阵手工内容（本文件除本节外均为生成物）。");
out.push("4. TC→REQ 自动映射为初稿口径；人工校对后更新分册内映射列即可，本矩阵下次生成自动吸收。");
out.push("5. 安全/缺陷工单关闭时同步更新生成脚本 ISSUES 数据并重跑；REQ 关联工单号仍在 SRS 来源列维护。");
out.push("");
writeFileSync(join(ROOT, "docs/traceability-matrix.md"), out.join("\n") + "\n");
console.log("REQs=" + reqs.size + " TCs=" + tcs.length + " noTc=" + noTc.length + " unknownReq=" + JSON.stringify([...unknownReq]));
