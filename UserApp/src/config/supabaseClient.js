import { createClient } from '@supabase/supabase-js';

const supabaseUrl = 'https://cvlbjuvbalanhlukhbfs.supabase.co';
const supabaseAnonKey =
  'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImN2bGJqdXZiYWxhbmhsdWtoYmZzIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NzYwNDQ0MzIsImV4cCI6MjA5MTYyMDQzMn0.NcObQ7bD4cLOyeV26rcsC3S1oWMT5g6e5aroEXvg60A';

export const supabase = createClient(supabaseUrl, supabaseAnonKey);
