import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import AsyncStorage from '@react-native-async-storage/async-storage';
import { useAuth } from '../navigation/AuthContext';

const FavoritesContext = createContext({
  favoriteIds: [],
  favoritesLoading: true,
  isFavorite: () => false,
  toggleFavorite: () => {},
});

const STORAGE_PREFIX = 'favorite-projects';

function buildStorageKey(userId) {
  return `${STORAGE_PREFIX}:${userId}`;
}

export function FavoritesProvider({ children }) {
  const { session } = useAuth();
  const userId = session?.user?.id || null;
  const [favoriteIds, setFavoriteIds] = useState([]);
  const [favoritesLoading, setFavoritesLoading] = useState(true);

  useEffect(() => {
    let active = true;

    async function loadFavorites() {
      if (!userId) {
        if (active) {
          setFavoriteIds([]);
          setFavoritesLoading(false);
        }
        return;
      }

      setFavoritesLoading(true);
      try {
        const raw = await AsyncStorage.getItem(buildStorageKey(userId));
        const parsed = raw ? JSON.parse(raw) : [];
        if (active) {
          setFavoriteIds(Array.isArray(parsed) ? parsed.map(String) : []);
        }
      } catch (error) {
        console.error('Failed to load favourite projects.', error);
        if (active) {
          setFavoriteIds([]);
        }
      } finally {
        if (active) {
          setFavoritesLoading(false);
        }
      }
    }

    loadFavorites();

    return () => {
      active = false;
    };
  }, [userId]);

  const persistFavoriteIds = useCallback(async (nextIds) => {
    if (!userId) {
      return;
    }

    try {
      await AsyncStorage.setItem(buildStorageKey(userId), JSON.stringify(nextIds));
    } catch (error) {
      console.error('Failed to save favourite projects.', error);
    }
  }, [userId]);

  const isFavorite = useCallback((projectId) => {
    return favoriteIds.includes(String(projectId));
  }, [favoriteIds]);

  const toggleFavorite = useCallback((projectId) => {
    const normalizedId = String(projectId);

    setFavoriteIds((currentIds) => {
      const nextIds = currentIds.includes(normalizedId)
        ? currentIds.filter((id) => id !== normalizedId)
        : [normalizedId, ...currentIds];

      persistFavoriteIds(nextIds);
      return nextIds;
    });
  }, [persistFavoriteIds]);

  return (
    <FavoritesContext.Provider
      value={{
        favoriteIds,
        favoritesLoading,
        isFavorite,
        toggleFavorite,
      }}
    >
      {children}
    </FavoritesContext.Provider>
  );
}

export function useFavorites() {
  return useContext(FavoritesContext);
}
