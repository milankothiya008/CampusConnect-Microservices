-- Decides whether a new one-time code may be sent, and records the send (F01 decision D9).
--
-- Redis runs a script as one step: no other command can run in the middle. So when 10 requests
-- arrive at the same moment, exactly one of them passes. A "check in Java, then write" version
-- would let several pass between the check and the write (a race condition).
--
-- KEYS[1]  cooldown key of this subject    otp:cooldown:<purpose>:<subjectId>
-- KEYS[2]  hourly counter of this inbox    otp:sent:<sha256(email)>
-- ARGV[1]  cooldown in seconds
-- ARGV[2]  maximum codes per inbox per hour
--
-- Returns {status, retryAfterSeconds}
--   status 1 = allowed (cooldown started, counter increased)
--   status 2 = the cooldown is still running
--   status 3 = the hourly limit for this inbox is reached

local cooldownLeft = redis.call('TTL', KEYS[1])
if cooldownLeft > 0 then
  return {2, cooldownLeft}
end

local sentThisHour = tonumber(redis.call('GET', KEYS[2]) or '0')
if sentThisHour >= tonumber(ARGV[2]) then
  return {3, redis.call('TTL', KEYS[2])}
end

redis.call('SET', KEYS[1], '1', 'EX', ARGV[1])
if redis.call('INCR', KEYS[2]) == 1 then
  redis.call('EXPIRE', KEYS[2], 3600)
end
return {1, 0}
