-- Upper-case existing location, coe_lab, and app_user.base_code values so utf8mb4_bin unique keys enforce case-insensitive uniqueness.
UPDATE location
   SET code = UPPER(TRIM(code))
 WHERE code <> UPPER(TRIM(code));

UPDATE coe_lab
   SET code = UPPER(TRIM(code))
 WHERE code <> UPPER(TRIM(code));

UPDATE app_user
   SET base_code = UPPER(TRIM(base_code))
 WHERE base_code IS NOT NULL
   AND base_code <> UPPER(TRIM(base_code));
