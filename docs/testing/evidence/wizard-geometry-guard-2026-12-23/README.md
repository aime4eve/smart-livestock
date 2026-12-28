# TODO #36 自交几何防护 — dev 部署 evidence（2026-12-23）

MR !133（merge 12ffb0029）合并后 dev 部署验证走查。dev 判据：容器内
`main.dart.js` md5 = 本地构建（`4714d42f…`）+ 种子账号登录 200。

## 截图

| 文件 | 内容 | 证明 |
| --- | --- | --- |
| ev-01-login.png | dev 登录页（BoviScout v1.0.1） | 新前端加载正常 |
| ev-03-after-login.png | OWNER（13800138000）登录后落地 | 认证链路无回归 |
| ev-04-ranch.png | 牧场页（HKT 主牧场，43 头牲畜） | 主页面无回归 |
| ev-05-zone-step1.png | 区域表单第 1 步（基本信息） | zone_form 流程入口正常 |
| ev-06-bowtie-retry.png | 区域表单第 2 步（几何来源：设备/手机轨迹/手动绘制/GPX） | 几何步骤 UI 与校验链路渲染正常（图中「包含关系校验通过」来自手动加点部分成功的多边形） |

## 覆盖局限（如实声明）

- **手机轨迹来源**在 web 端需浏览器 geolocation 现场采集，headless 走查
  无法模拟走圈 GPS 流——该路径（QA 12-22 现场 bug 的正主）留待 QA 真机
  走圈复测（12-23 围栏验证测试一并做）。
- **自交红字负证**（「几何自交：请删除或拖正造成交叉的顶点后再继续。」+
  禁用下一步/保存）由 widget 测试背书：
  `site_management_test.dart`「TODO #36 zone form blocks a
  self-intersecting zone ring」（bowtie 直接注入 initialPoints，断言红字
  显示、保存 onPressed 为 null、createZone 零调用），随 MR !133 全量预检
  绿（1295 过 / 4 跳过 / 0 失败）。
- headless CDP 对 flutter_map 点击加点不稳定（部分点击未形成预期 bowtie
  顶点序），故未在浏览器内复现红字——非功能缺陷，交互注入手段限制。
