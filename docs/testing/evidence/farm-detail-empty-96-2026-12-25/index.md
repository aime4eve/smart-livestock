# #96 牧场详情整页空态修复 — dev 复测留证（2026-12-25）

环境：dev https://172.22.1.123:19443 ，构建 v1.0.1-b922（MR !141 合入 master 1d9a0e57 后的部署），种子账号 B2B Admin。

| # | 截图 | 场景 | 结论 |
| --- | --- | --- | --- |
| 01 | 01-farms-list-before.png | 「旗下牧场」列表（3 场） | 基线 |
| 02 | 02-existing-farm-detail.png | 点开既有牧场 South Hill Ranch | 详情正常渲染 |
| 03 | 03-create-form-region-changsha.png | 「新建牧场」表单：changsha 瓦片区域，坐标自动填充 | 表单可用 |
| 04 | 04-create-form-filled.png | 名称 AU-Repro-96c-dev 填妥 | 待提交 |
| 05 | 05-farms-list-after-create.png | 「创建牧场」后列表 3→4 | 创建成功 |
| 06 | 06-newfarm20-detail-early-2s.png | 点击新场卡（id=20）后 2 秒 | 内容渲染中，无整页空态 |
| 07 | 07-newfarm20-detail-settled-6s.png | 点击后 6 秒 | 统计 0/0/0、区块齐全，原缺陷未复现 |
| 08 | 08-nonexistent-farm-99999-empty-state.png | 直访 /b2b/admin/farms/99999 | 框架完整，内容区居中「暂无数据」友好空态 |

复现牧场 id=20 已按软删设计清理（deleted_at），列表复核恢复 3 场。
工单评论：issues/96#note_6004。test 侧同构建复测待 test 环境部署授权后补充。
