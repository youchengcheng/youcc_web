-- 记录一次登录失败：原子执行「计数 + 首次设置过期时间 + 达阈值写锁定并清零」
-- KEYS[1] 失败计数键
-- KEYS[2] 锁定标记键
-- ARGV[1] 过期秒数（同时是锁定时长与失败计数的静默过期时间）
-- ARGV[2] 达到锁定阈值
-- 返回值：本次计数后的连续失败次数（触发锁定时返回触发时的次数）
local failures = redis.call('INCR', KEYS[1])
-- 首次失败设置过期时间：过期内无新失败则计数自动清零，对应「连续」失败
if failures == 1 then
    redis.call('EXPIRE', KEYS[1], ARGV[1])
end
-- 达到阈值：写入锁定标记（有效期即锁定时长），并清零失败计数
if failures >= tonumber(ARGV[2]) then
    redis.call('SET', KEYS[2], '1', 'EX', ARGV[1])
    redis.call('DEL', KEYS[1])
end
return failures
