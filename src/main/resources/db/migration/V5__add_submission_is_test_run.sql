ALTER TABLE public.submissions
    ADD COLUMN is_test_run boolean NOT NULL DEFAULT false;
