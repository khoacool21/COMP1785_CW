-- ============================================================
-- COMP1786 Auth Setup — run in Supabase Dashboard → SQL Editor
-- ============================================================

-- 1. Create profiles table
CREATE TABLE IF NOT EXISTS public.profiles (
  id          UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  email       TEXT NOT NULL,
  full_name   TEXT DEFAULT '',
  role        TEXT NOT NULL DEFAULT 'user' CHECK (role IN ('user', 'admin')),
  created_at  TIMESTAMPTZ DEFAULT now(),
  updated_at  TIMESTAMPTZ DEFAULT now()
);

-- 2. Enable RLS
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;

-- 3. RLS policies
-- Users read their own profile
CREATE POLICY "profiles_select_own"
  ON public.profiles FOR SELECT
  USING (auth.uid() = id);

-- Helper avoids recursive RLS checks when admin policies need to inspect profiles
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

-- Admins read all profiles
CREATE POLICY "profiles_select_all_for_admin"
  ON public.profiles FOR SELECT
  USING (public.is_admin_user());

-- Users update their own profile (full_name only — role is read-only)
CREATE POLICY "profiles_update_own"
  ON public.profiles FOR UPDATE
  USING (auth.uid() = id)
  WITH CHECK (auth.uid() = id);

-- Users can create their own profile row if an older account is missing one
CREATE POLICY "profiles_insert_own"
  ON public.profiles FOR INSERT
  WITH CHECK (auth.uid() = id);

-- Admins update any profile (including role promotion)
CREATE POLICY "profiles_update_for_admin"
  ON public.profiles FOR UPDATE
  USING (public.is_admin_user())
  WITH CHECK (public.is_admin_user());

-- 4. Trigger: auto-create profile on signup
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER LANGUAGE plpgsql SECURITY DEFINER SET search_path = public
AS $$
BEGIN
  INSERT INTO public.profiles (id, email, full_name, role)
  VALUES (
    NEW.id,
    NEW.email,
    COALESCE(NEW.raw_user_meta_data->>'full_name', ''),
    'user'
  );
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- Optional one-time backfill for older accounts created before the trigger existed:
-- INSERT INTO public.profiles (id, email, full_name, role)
-- SELECT
--   u.id,
--   u.email,
--   COALESCE(u.raw_user_meta_data->>'full_name', ''),
--   'user'
-- FROM auth.users u
-- LEFT JOIN public.profiles p ON p.id = u.id
-- WHERE p.id IS NULL;
--
-- Promote a specific admin account after the backfill:
-- UPDATE public.profiles
-- SET role = 'admin'
-- WHERE email = 'your-admin-email@example.com';

-- If you already created the old recursive admin policies, replace them with:
-- DROP POLICY IF EXISTS "profiles_select_all_for_admin" ON public.profiles;
-- DROP POLICY IF EXISTS "profiles_update_for_admin" ON public.profiles;
--
-- CREATE OR REPLACE FUNCTION public.is_admin_user()
-- RETURNS BOOLEAN
-- LANGUAGE sql
-- SECURITY DEFINER
-- SET search_path = public
-- AS $$
--   SELECT EXISTS (
--     SELECT 1
--     FROM public.profiles
--     WHERE id = auth.uid() AND role = 'admin'
--   );
-- $$;
--
-- REVOKE ALL ON FUNCTION public.is_admin_user() FROM PUBLIC;
-- GRANT EXECUTE ON FUNCTION public.is_admin_user() TO authenticated;
--
-- CREATE POLICY "profiles_select_all_for_admin"
--   ON public.profiles FOR SELECT
--   USING (public.is_admin_user());
--
-- CREATE POLICY "profiles_update_for_admin"
--   ON public.profiles FOR UPDATE
--   USING (public.is_admin_user())
--   WITH CHECK (public.is_admin_user());
