-- 固定窗口限流：原子执行「计数 + 首次设置过期时间」
-- KEYS[1] 计数键
-- ARGV[1] 窗口时长（秒）
-- 返回值：本次计数后的次数
local count = redis.call('INCR', KEYS[1])
-- 窗口内第一次计数才设置 TTL，窗口到期键由 Redis 自动删除
if count == 1 then
    redis.call('EXPIRE', KEYS[1], ARGV[1])
end
return count
