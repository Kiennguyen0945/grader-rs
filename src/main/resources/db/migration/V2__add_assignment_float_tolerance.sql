ALTER TABLE public.assignments
    ADD COLUMN float_abs_eps double precision,
    ADD COLUMN float_rel_eps double precision;
