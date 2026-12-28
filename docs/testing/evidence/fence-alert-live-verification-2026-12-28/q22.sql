\echo === 围栏63/64 更新时间与版本
SELECT id, name, status, alert_on_exit, buffer_distance, version,
       to_char(created_at,'MM-DD HH24:MI') AS created, to_char(updated_at,'MM-DD HH24:MI:SS') AS updated
FROM fences WHERE farm_id=1 ORDER BY id;
\echo === 用户2是谁
SELECT id, username, real_name, user_type FROM users WHERE id=2;
\echo === 5条ACTIVE告警的消息参数
SELECT id, message_key, message_args FROM alerts WHERE id IN (12717,12718,12719,12720,12721);
