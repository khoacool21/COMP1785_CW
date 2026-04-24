/**
 * navigationService.js
 *
 * Centralises the root navigation ref so any screen can call
 * navigationService.navigate(...) regardless of nesting depth.
 *
 * App.js sets navigationService.setNavigator(ref) on mount.
 * All screens import and use the service instead of raw navigation.
 */
import React from 'react';

// ── The single source of truth for the root navigator ─────────────────────
let navigator = null;

export const navigationService = {
  /** Called once in App.js to register the root navigator ref */
  setNavigator(ref) {
    navigator = ref;
  },

  /** Navigate to a screen in any navigator the root container knows about */
  navigate(...args) {
    navigator?.navigate(...args);
  },

  /** Go back one screen */
  goBack() {
    navigator?.goBack();
  },

  /** True once App.js has mounted and registered the navigator */
  isReady() {
    return navigator !== null;
  },
};
