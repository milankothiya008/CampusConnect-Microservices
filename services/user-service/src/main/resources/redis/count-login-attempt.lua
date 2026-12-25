-- Counts one sign-in attempt for an account and says whether it may go ahead (F02 D8).
--
-- Counting happens BEFORE the password is checked, in one script: 100 parallel guesses can't all
-- slip past a "check first, count later" gap (the same idea as reserve-send.lua).
--
-- KEYS[1]  login:attempts:<sha256(email)>
-- ARGV[1]  maximum attempts per window
-- ARGV[2]  window in seconds
--
-- Returns {allowed, retryAfterSeconds}
--   allowed 1 = go ahead and check the password
--   allowed 0 = limit reached; retryAfterSeconds = when the window ends

local attempts = redis.call('INCR', KEYS[1])
if attempts == 1 then
  redis.call('EXPIRE', KEYS[1], ARGV[2])
end

if attempts > tonumber(ARGV[1]) then
  return {0, redis.call('TTL', KEYS[1])}
end
return {1, 0}
