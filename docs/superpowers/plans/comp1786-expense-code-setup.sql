-- Run in Supabase Dashboard -> SQL Editor for the coursework project.
-- Adds the user-entered business expense ID field required by both apps.

ALTER TABLE public.expenses
ADD COLUMN IF NOT EXISTS expense_code TEXT;

UPDATE public.expenses
SET expense_code = NULL
WHERE expense_code IS NOT NULL
  AND btrim(expense_code) = '';

CREATE UNIQUE INDEX IF NOT EXISTS expenses_expense_code_unique
ON public.expenses (lower(expense_code))
WHERE expense_code IS NOT NULL
  AND btrim(expense_code) <> '';
