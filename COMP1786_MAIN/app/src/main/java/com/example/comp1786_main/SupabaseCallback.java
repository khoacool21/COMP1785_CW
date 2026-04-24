package com.example.comp1786_main;

/**
 * Callback interface for async Supabase operations.
 * onSuccess is always dispatched on the main thread.
 */
public interface SupabaseCallback<T> {
    void onSuccess(T result);
    void onFailure(Exception e);
}
