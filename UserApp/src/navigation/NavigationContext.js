import React, { createContext, useContext } from 'react';

export const HomeStackContext = createContext(null);

export function useHomeStack() {
  return useContext(HomeStackContext);
}
