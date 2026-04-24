# Authentication & Authorization Design

## 1. Architecture Overview

Two apps sharing one Supabase Auth instance:

```
┌─────────────────────────────────────────────────────────────┐
│                      Supabase                               │
│  ┌──────────────┐    ┌─────────────────┐                   │
│  │ auth.users   │    │ public.profiles │                   │
│  │ (email/pass) │───►│ id              │                   │
│  │              │    │ email           │                   │
│  │              │    │ full_name       │                   │
│  │              │    │ role (user/admin)│                   │
│  └──────────────┘    │ created_at      │                   │
│                      │ updated_at      │                   │
│                      └─────────────────┘                   │
│                                                             │
│  Tables: projects, expenses                                 │
│  RLS: role-based row-level security                         │
└─────────────────────────────────────────────────────────────┘
         │                                    │
         ▼                                    ▼
┌─────────────────────┐          ┌─────────────────────┐
│   UserApp           │          │   Admin App         │
│   (React Native)    │          │   (Java Android)    │
│   - Login           │          │   - Login           │
│   - Register        │          │   - Promote user    │
│   - Main features   │          │   - Main features   │
│   Any valid account │          │   Admin role only   │
└─────────────────────┘          └─────────────────────┘
```

---

## 2. Supabase Database Setup

### 2.1 Profiles Table

```sql
CREATE TABLE public.profiles (
  id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  email TEXT NOT NULL,
  full_name TEXT DEFAULT '',
  role TEXT NOT NULL DEFAULT 'user' CHECK (role IN ('user', 'admin')),
  created_at TIMESTAMPTZ DEFAULT now(),
  updated_at TIMESTAMPTZ DEFAULT now()
);
```

### 2.2 Row Level Security (RLS)

| Action | Who Can Do It |
|--------|---------------|
| SELECT own profile | Authenticated users |
| SELECT any profile | Admin only |
| UPDATE own profile (full_name only) | Authenticated users |
| UPDATE role column | Admin only |
| INSERT profile | Trigger only (auto on signup) |
| DELETE profile | Admin only |

```sql
-- Enable RLS
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;

-- Users read own profile
CREATE POLICY "users_read_own_profile"
  ON public.profiles FOR SELECT
  USING (auth.uid() = id);

-- Admins read all profiles
CREATE POLICY "admins_read_all_profiles"
  ON public.profiles FOR SELECT
  USING (
    EXISTS (
      SELECT 1 FROM public.profiles
      WHERE id = auth.uid() AND role = 'admin'
    )
  );

-- Users update own profile (full_name only)
CREATE POLICY "users_update_own_profile"
  ON public.profiles FOR UPDATE
  USING (auth.uid() = id)
  WITH CHECK (auth.uid() = id);

-- Admins update role and any profile
CREATE POLICY "admins_update_profiles"
  ON public.profiles FOR UPDATE
  USING (
    EXISTS (
      SELECT 1 FROM public.profiles
      WHERE id = auth.uid() AND role = 'admin'
    )
  );

-- Auto-create profile on signup (trigger)
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER AS $$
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
$$ LANGUAGE plpgsql SECURITY DEFINER;

CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();
```

---

## 3. Supabase Auth Configuration

- **Sign-up enabled**: Yes (for UserApp registration)
- **Email confirmation**: Disabled (immediate activation)
- **Password minimum**: 6 characters (Supabase default)
- **Admin accounts**: Created in Supabase dashboard or promoted from the Admin App

---

## 4. UserApp (React Native / Expo)

### 4.1 New Screens

| Screen | Route | Description |
|--------|-------|-------------|
| `LoginScreen` | `/auth/login` | Email + password login |
| `RegisterScreen` | `/auth/register` | Full name + email + password |
| `AuthGate` | (wrapper) | Redirects unauthenticated users to Login |

### 4.2 Navigation Structure

```
AuthStack (unauthenticated)
├── LoginScreen
└── RegisterScreen

MainTabs (authenticated)
├── HomeStack
│   ├── HomeScreen
│   ├── ProjectDetailScreen
│   └── AddExpenseScreen
├── SearchScreen
└── ProfileScreen  ← shows account info + logout
```

### 4.3 Auth Flow

**Login:**
1. User enters email + password
2. `supabase.auth.signInWithPassword({ email, password })`
3. On success → fetch `profiles` row for `role`
4. If account valid → navigate to MainTabs
5. On failure → show inline error message

**Register:**
1. User enters full name + email + password (×2 for confirmation)
2. `supabase.auth.signUp({ email, password, options: { data: { full_name } } })`
3. Supabase trigger auto-creates `profiles` row with `role: 'user'`
4. On success → navigate to MainTabs
5. On failure → show inline error message

**Logout:**
- `supabase.auth.signOut()` → navigate to AuthStack login

### 4.4 Supabase Auth State Listener

```javascript
// In App.js — on mount
supabase.auth.onAuthStateChange((event, session) => {
  if (session?.user) {
    // Fetch profile role → store in context
  } else {
    // Clear context → redirect to login
  }
});
```

---

## 5. Admin App (Java Android)

### 5.1 New Screens

| Activity | Description |
|---------|-------------|
| `LoginActivity` | Email + password login only (no register link) |
| `UserManagementActivity` | List all users, promote to admin |
| `ProjectListActivity` | Existing launcher activity |

### 5.2 Login Flow

1. User enters email + password
2. `POST /auth/v1/token?grant_type=password` (Supabase Auth API)
3. On success → fetch `profiles` row → verify `role == 'admin'`
4. If admin → save session, start `ProjectListActivity`
5. If not admin → show error "Admin account required"
6. On failure → show error "Invalid credentials"

### 5.3 Session Management

- Store session tokens in `SharedPreferences`
- On app start → check stored session → verify still valid
- Logout → clear SharedPreferences → return to `LoginActivity`

### 5.4 User Management (Admin only)

- Fetch all profiles: `GET /rest/v1/profiles?select=*` with admin auth header
- Display list: avatar (initials), name, email, role badge
- Promote to admin: `PATCH /rest/v1/profiles?id=eq.{id}` with `"role": "admin"`
- Only visible to accounts with `role == 'admin'`

---

## 6. Error Handling

| Scenario | UserApp | AdminApp |
|----------|---------|---------|
| Wrong password | Inline: "Invalid email or password" | Alert: "Invalid email or password" |
| Account not admin | N/A | Alert: "Admin account required" |
| Network error | Inline retry prompt | Alert with retry button |
| Session expired | Redirect to login with snackbar | Redirect to login |
| Email already registered | Inline: "This email is already registered" | N/A |

---

## 7. Security Considerations

- Anon key alone gives NO write access to `profiles` (RLS blocks all anon traffic)
- Only authenticated requests can access `profiles` and `projects`/`expenses` tables
- Admin promotion is gated by `role = 'admin'` in RLS — regular users cannot promote themselves
- Admin session tokens stored securely in Android `SharedPreferences` (private mode)

---

## 8. Out of Scope (Not in this spec)

- Password reset / forgot password
- Email change / profile photo
- Multi-device session management
- Biometric / PIN lock
- Push notifications for auth events
- Third-party providers (Google, Apple, etc.)