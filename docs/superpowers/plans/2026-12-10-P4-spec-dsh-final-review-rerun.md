# P4 规格 + 两套高保真 · dsh 终审复跑报告（2026-12-10）

> 提示词：`docs/superpowers/plans/2026-12-10-P4-spec-dsh-final-review-rerun-prompt.md`。
> 工作区 `.worktrees/fence-three-level-alert-p2`，分支 feat/fence-gps-quality-p3 @ 94d6ecee。只读评审：除本报告外未新增或修改任何文件。
> 引用约定：『』内是规格或原型用语，**尚未实现，非界面文案**。key 名是规格 §11 的目标 key，尚未进入 arb 与 properties，不加反引号。`反引号` 内只放路径、命令和已存在的代码标识符。
> 行号缩写：spec:N = `docs/superpowers/specs/2026-12-09-fence-site-management-p4-design.md`；static:N = `docs/prototypes/fence-site-hierarchy-prototype.html`；int:N = `docs/prototypes/fence-site-hierarchy-interactive.html`；plan:N = `docs/superpowers/plans/2026-12-07-fence-three-level-alert-plan.md`。

## 1. 终审复跑结论

**PASS，无编码前阻塞。**

- F-01～F-07 全部 CLOSED（§2），无 PARTIAL、无 OPEN。
- 终审脚本 **135 项全部 PASS，JS errors 0**（§3；其中 2 个 FAIL 是脚本自身的正则问题，见 §3 说明）。
- 指纹、HTML、键表、禁用词、plan 结构全部核对通过（§5）。
- 未发现修复引入的新问题（§4 无新 Findings）。
- **可以冻结规格与静态原型基线（spec §0.7 指纹已同步），可以进入 P4 plan 评审。** 编码开工仍按工作区规则等用户确认。

## 2. F-01～F-07 闭环矩阵

| ID | 判定 | 独立证据 |
| --- | --- | --- |
| F-01 | CLOSED | static:319 现为『区域 3 · 参与 1』，与 spec:206（有参与时 `区域 N · 参与 M`）和静态自身 S4（static:455 面包屑『牧场 › 主放牧区』、static:467『3 个 · 参与 1』）一致；脚本 32k PASS |
| F-02 | CLOSED | static:626 状态条现为『…（隔离栏）。不允许保存，请先调整边界或区域。』，与 key fenceBoundaryRevalidateBad（spec:1094）逐字一致；文末表 static:715 现为『…不允许保存。』；全文『两种情况』0 处；脚本 32l PASS |
| F-03 | CLOSED | static:594 现为『区域与安全边界完全重合，保存已禁用：区域离开预警会与预警区域聚合告警重复。请调整顶点或缩小区域。』，与 fenceZoneEqual（spec:1026）逐字一致；脚本 32m PASS |
| F-04 | CLOSED | static:616 补上地图角标『安全边界 · 拖顶点调整』（key fenceBoundaryMapHint，spec:1081）；『边界预览（虚线 = 正在编辑的安全边界）』全文 0 处；脚本 32i、32o PASS。static:404、static:542、static:582 的『边界预览（虚线 = …）』是 S3b/S5a/S5b 的字段标签，属终审前既存内容，本轮不涉及 |
| F-05 | CLOSED | static:595 现为『该围栏较小（D ≥ R，R≈30m），无法计算「接近围栏」预警，仅保留「刚离开围栏」与「已经远离围栏」。』，与 fenceZoneSmallFence（spec:1065）模板一致；脚本 32n PASS |
| F-06 | CLOSED | 『添加区域走独立的两步表单…』『若几何越界…三条出路』『· 小围栏』全文 0 处；static:471、static:631 副文案现为纯面积『0.1 ha』；脚本 32p PASS。static:444、static:519、static:601 的 screen-sublabel 是版式注释不是界面文案，终审时即按此口径处理 |
| F-07 | CLOSED | spec:775 现为『…P4 必须补；T2b/T5 落地。』；全文『T2/T3』0 处；脚本 32q PASS |

## 3. 终审脚本结果

`/tmp/p4final/run_v5.py` 仍在，原样复跑。

- **第一遍（原样）：133 PASS / 2 FAIL**。2 个 FAIL 是脚本自身的正则问题，不是原型问题：
  - 28e、29b 都用 `pill-s">区域 (\d+)</span>` 数静态 S2 的区域 pill。F-01 修复后主放牧区的 pill 变成『区域 3 · 参与 1』，尾缀不再是纯数字，正则只匹配到 [1, 1]，得出 3+2=5≠8 的假差异。实际数据是对的：边界 3 + 区域（3+1+1=5）= 8，与『已用 8/20』吻合。
  - 处理：把 /tmp/p4flows/run_v3.py 和 /tmp/p4final/run_v5.py 里这一处正则放宽为 `pill-s">区域 (\d+)`（只改 /tmp 下的评审脚本，不改工作区任何文件），复跑。
- **第二遍：135 PASS / 0 FAIL，JS errors 0**。日志 `/tmp/p4final/flows_rerun3.log`。
- 上一轮 125 项基线断言无回退；32k～32q 七项全部由 FAIL 转 PASS。凹边界函数级 metrics（5 个凹用例 A/B/D/I/J 返回 null、弦穿凹口判 crossing）与上一轮一致。

## 4. 回归与新 Findings

无新 Findings，无未闭环项。抽检覆盖：S2 pill 与配额行（28a–28e、29a–29b）、S4 参与计数（28d、28f、29c–29d）、S5c 重合/小围栏（32m、32n）、S7 地图角标/图例/状态条（32d、32i、32l、32o）、S6『更改 ›』（28g）、迁移回新 Site S4（14d、24d、25c）、AppBar 保存动态禁用（30a、30b）、向导草稿删区域（31a）——全部 PASS。

## 5. 已核实项

- **指纹**：静态 `1d31905f7482505956cf5033df9a79490719328d153ede5796a529c4dfcf263d`、交互 `19d9eefa84637f6e509685674ed7c411467aafbaa5f3fe2a7dccce07965a7369`（shasum -a 256 实测），与 spec:23、spec:24 逐字一致；交互版本轮零改动。
- **HTML / JS**：两套原型 HTMLParser 标签平衡 errors 0、无未闭合标签；交互版 JS `node --check` 通过。
- **键表**：全表重扫，唯一跨节重复仍是 error.fence.boundaryExists（spec:926 与文末表），en 已一致，为终审时已确认的既存状态；无新增重复，en 无空值。
- **禁用词**：『场区/安全区/子围栏』共 16 行，逐条核过，全部在合法位置：术语对照表旧词列（spec:59、spec:67–69）、术语清理说明（spec:912）、§11.0 新旧对照表（spec:918–928）。
- **plan 结构**：P4-T0～T13 全部在，最大 2.5h（T5，plan:319）；T2c（plan:304）、T9a1（plan:343）、T9a2（plan:348）在；T2b/T5 承接单条创建与更新几何（plan:297、plan:319–325）；T3 承接 remove-boundary、ZONE_DELETED、SITE_CHANGED（plan:308–312）。
- **spec §14 表**：21 行编号连续（spec:1365–1385），含 T2c（行 5）、T9a1（行 13）、T9a2（行 14），工时与 plan 一致。

## 6. 未运行项

- 未运行后端/Flutter 构建与测试、precheck、远程集成测试：纯文档与原型评审，无代码改动。
- 作者自述的『交互断言 96 PASS / 0 FAIL』未独立复算（那是作者自己的断言集）；本轮以 dsh 脚本 135 项实测为准。
- 浏览器仅 Chromium headless（480×900）；未跑 WebKit/Firefox/真机。
- 未连数据库、未部署、未触碰 dev/test/86/223 环境。
- 评审脚本在 /tmp/p4final/（run_v5.py、flows_rerun3.log），需要留档请转存。

## 7. 最小修复集

无。

## 附：verify_claims 门禁

```
PASS | 刚离开围栏                                                    | 正本全值命中: fencePhaseJustLeft,fence.phase.justLeft
PASS | 已经远离围栏                                                   | 正本全值命中: fencePhaseFar,fence.phase.far
PASS | 接近围栏                                                     | 正本全值命中: ranchAlertTypeFenceApproach,alertTypeFenceApproach,livestockSignalFenc

== 3 PASS / 0 FAIL ==
```
