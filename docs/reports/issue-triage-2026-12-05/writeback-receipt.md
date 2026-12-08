# 32 单评论与标签写回回执（2026-12-05）

写入方式：GitLab API（project 190），评论署名 `— HKTAgentic（2026-12-05）`，写后逐单回读校验 note id 与标签。

| # | note id | state | labels |
|---|---|---|---|
| 24 | 3155 | opened | status::in-review, type::bug |
| 25 | 3156 | opened | status::in-review, type::bug |
| 27 | 3158 | opened | status::in-review, type::bug |
| 29 | 3160 | opened | status::in-review, type::bug |
| 30 | 3161 | opened | status::in-review, type::bug |
| 31 | 3163 | opened | status::backlog, type::bug |
| 32 | 3164 | opened | status::in-review, type::bug |
| 33 | 3166 | opened | status::in-review, type::bug |
| 34 | 3168 | opened | type::bug |
| 35 | 3170 | opened | status::in-review, type::bug |
| 36 | 3171 | opened | status::in-review, type::bug |
| 45 | 3174 | opened | status::todo, type::bug |
| 46 | 3176 | opened | status::todo, type::bug |
| 47 | 3177 | opened | status::todo, type::bug |
| 48 | 3178 | opened | status::todo, type::bug |
| 49 | 3179 | opened | status::todo, type::bug |
| 50 | 3180 | opened | status::todo, type::bug |
| 51 | 3181 | opened | status::todo, type::bug |
| 52 | 3182 | opened | status::need-info, type::bug |
| 53 | 3183 | opened | status::need-info, type::bug |
| 54 | 3185 | opened | status::todo, type::bug |
| 55 | 3186 | opened | status::in-review, type::bug |
| 56 | 3188 | opened | status::in-review, type::bug |
| 57 | 3189 | opened | status::need-info, type::bug |
| 59 | 3190 | opened | status::in-review, type::bug |
| 71 | 3191 | opened | status::need-info, type::bug |
| 72 | 3192 | opened | status::need-info, type::bug |
| 73 | 3193 | opened | status::need-info, type::bug |
| 75 | 3194 | opened | status::need-info, type::bug |
| 76 | 3196 | closed | resolution::dropped, type::bug |
| 77 | 3197 | opened | status::need-info, type::bug |
| 78 | 3198 | opened | status::parked, type::bug |

统计：32 条评论全部回读命中；#76 已关闭并打 `resolution::dropped`；#34 因先删后加同标签导致净空，已单独补回 `status::todo`。

标签分布：status::todo 9、status::in-review 12、status::need-info 8、status::parked 1、status::backlog 1、resolution::dropped 1。
