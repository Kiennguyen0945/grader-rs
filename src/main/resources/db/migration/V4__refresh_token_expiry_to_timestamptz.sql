-- V3 stored expiry values without a timezone. Interpret those existing values as UTC.
ALTER TABLE public.refresh_tokens
    ALTER COLUMN expires_at TYPE timestamp(6) with time zone
    USING expires_at AT TIME ZONE 'UTC';
