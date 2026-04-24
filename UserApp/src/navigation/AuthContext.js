import React, { createContext, useContext, useEffect, useState } from 'react';
import { supabase } from '../config/supabaseClient';

const AuthContext = createContext({});

function normalizeRole(role) {
  return role === 'admin' || role === 'user' ? role : null;
}

function getFullNameFromUser(user) {
  return user?.user_metadata?.full_name || user?.user_metadata?.name || '';
}

function getRoleFromUser(user) {
  if (!user) {
    return null;
  }

  return normalizeRole(user.app_metadata?.role) || normalizeRole(user.user_metadata?.role);
}

function normalizeIdentityValue(value) {
  return String(value || '').trim().toLowerCase();
}

function getDisplayName(profile, user, role) {
  const fullName = profile?.full_name?.trim() || getFullNameFromUser(user).trim();

  if (fullName) {
    return fullName;
  }

  if (role === 'admin') {
    return 'Admin Account';
  }

  return user?.email || 'Unknown User';
}

function getDisplayEmail(profile, user) {
  return profile?.email || user?.email || 'No email available';
}

function buildOwnershipKeys(profile, user, role) {
  const values = [
    profile?.full_name,
    getFullNameFromUser(user),
    profile?.email,
    user?.email,
    getDisplayName(profile, user, role),
  ];

  return new Set(values.map(normalizeIdentityValue).filter(Boolean));
}

function buildFallbackProfile(user) {
  if (!user) {
    return null;
  }

  return {
    id: user.id,
    email: user.email || '',
    full_name: getFullNameFromUser(user),
    role: getRoleFromUser(user),
    created_at: user.created_at || null,
  };
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(null);
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    // Get initial session
    supabase.auth.getSession().then(({ data: { session: initialSession } }) => {
      setSession(initialSession);
      if (initialSession?.user) fetchProfile(initialSession.user);
      setLoading(false);
    });

    // Listen for auth state changes
    const { data: { subscription } } = supabase.auth.onAuthStateChange(
      async (_event, newSession) => {
        setSession(newSession);
        if (newSession?.user) {
          await fetchProfile(newSession.user);
        } else {
          setProfile(null);
        }
      }
    );

    return () => subscription.unsubscribe();
  }, []);

  async function fetchProfile(user) {
    const fallbackProfile = buildFallbackProfile(user);
    const { data, error } = await supabase
      .from('profiles')
      .select('*')
      .eq('id', user.id)
      .maybeSingle();

    if (data) {
      setProfile({
        ...fallbackProfile,
        ...data,
      });
    } else {
      setProfile(fallbackProfile);
    }
  }

  async function signIn(email, password) {
    const { data, error } = await supabase.auth.signInWithPassword({ email, password });
    if (error) throw error;
    return data;
  }

  async function signUp(email, password, fullName) {
    const { data, error } = await supabase.auth.signUp({
      email,
      password,
      options: {
        data: { full_name: fullName },
      },
    });
    if (error) throw error;
    return data;
  }

  async function signOut() {
    const { error } = await supabase.auth.signOut();
    if (error) throw error;
  }

  const resolvedRole = profile?.role || getRoleFromUser(session?.user);
  const displayName = getDisplayName(profile, session?.user, resolvedRole);
  const displayEmail = getDisplayEmail(profile, session?.user);
  const ownershipKeys = buildOwnershipKeys(profile, session?.user, resolvedRole);

  function canEditExpense(expense) {
    if (!expense) {
      return false;
    }

    if (resolvedRole === 'admin') {
      return true;
    }

    return ownershipKeys.has(normalizeIdentityValue(expense.claimant));
  }

  return (
    <AuthContext.Provider
      value={{
        session,
        profile,         // { id, email, full_name, role }
        resolvedRole,
        displayName,
        displayEmail,
        loading,
        signIn,
        signUp,
        signOut,
        canEditExpense,
        isAdmin: resolvedRole === 'admin',
        isAuthenticated: !!session,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
