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
