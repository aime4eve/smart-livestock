SELECT now() AS now_rendered,
       current_setting('TimeZone') AS session_tz,
       (now() AT TIME ZONE 'Asia/Shanghai') AS beijing_wall,
       (now() AT TIME ZONE 'UTC') AS utc_wall;
