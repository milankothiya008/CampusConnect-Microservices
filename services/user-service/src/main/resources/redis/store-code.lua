-- Stores the hash of a new code, replacing any older code of the same subject.
-- One script, so the code can never exist without its expiry time.
--
-- KEYS[1]  code key       otp:code:<purpose>:<subjectId>
-- ARGV[1]  HMAC hash of the code (the code itself is never stored)
-- ARGV[2]  time to live in milliseconds

redis.call('DEL', KEYS[1])
redis.call('HSET', KEYS[1], 'hash', ARGV[1], 'attempts', 0)
redis.call('PEXPIRE', KEYS[1], ARGV[2])
return 1
