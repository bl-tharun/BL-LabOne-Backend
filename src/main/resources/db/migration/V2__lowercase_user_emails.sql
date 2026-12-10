-- BLO-09: normalize any pre-existing mixed-case emails so utf8mb4_bin lower-case lookups always match.
UPDATE app_user
   SET email = LOWER(TRIM(email))
 WHERE email <> LOWER(TRIM(email));
