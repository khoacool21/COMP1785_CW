-- ============================================================
-- Fix profiles RLS recursion in Supabase
-- ============================================================
-- Symptom:
--   GET /rest/v1/profiles?... returns:
--   500 {"code":"42P17","message":"infinite recursion detected in policy for relation \"profiles\""}
--
-- Cause:
--   An RLS policy on public.profiles queries public.profiles directly.
--   That makes Postgres recurse into the same policy again.
--
-- Fix:
--   Replace the recursive admin policies with a SECURITY DEFINER helper.

DROP POLICY IF EXISTS "profiles_select_all_for_admin" ON public.profiles;
DROP POLICY IF EXISTS "profiles_update_for_admin" ON public.profiles;

CREATE OR REPLACE FUNCTION public.is_admin_user()
RETURNS BOOLEAN
LANGUAGE sql
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.profiles
    WHERE id = auth.uid() AND role = 'admin'
  );
$$;

REVOKE ALL ON FUNCTION public.is_admin_user() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_admin_user() TO authenticated;

CREATE POLICY "profiles_select_all_for_admin"
  ON public.profiles FOR SELECT
  USING (public.is_admin_user());

CREATE POLICY "profiles_update_for_admin"
  ON public.profiles FOR UPDATE
  USING (public.is_admin_user())
  WITH CHECK (public.is_admin_user());

-- Optional sanity checks after the fix:
-- SELECT * FROM public.profiles;
-- SELECT public.is_admin_user();
