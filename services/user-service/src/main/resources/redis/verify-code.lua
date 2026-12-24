-- Checks a submitted code: compare, count the attempt, delete the code when used or used up.
-- One script, so parallel guesses can't get more than the allowed number of attempts, and a
-- correct code can be used only once, even by two requests at the same moment.
--
-- KEYS[1]  code key       otp:code:<purpose>:<subjectId>
-- ARGV[1]  HMAC hash of the submitted code
-- ARGV[2]  maximum wrong attempts
--
-- Returns {status, attemptsLeft}
--   status  1 = correct (the code is deleted)
--   status  0 = wrong; attemptsLeft = 0 means the code is now deleted
--   status -1 = no active code: never issued, expired, already used, or locked

local storedHash = redis.call('HGET', KEYS[1], 'hash')
if not storedHash then
  return {-1, 0}
end

if storedHash == ARGV[1] then
  redis.call('DEL', KEYS[1])
  return {1, 0}
end

local attempts = redis.call('HINCRBY', KEYS[1], 'attempts', 1)
local attemptsLeft = tonumber(ARGV[2]) - attempts
if attemptsLeft <= 0 then
  redis.call('DEL', KEYS[1])
  return {0, 0}
end
return {0, attemptsLeft}
