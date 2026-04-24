import { useState, useEffect, useCallback } from 'react';
import {
  View,
  Text,
  FlatList,
  TouchableOpacity,
  ScrollView,
  StyleSheet,
  ActivityIndicator,
  RefreshControl,
  SafeAreaView,
} from 'react-native';
import { supabase } from '../config/supabaseClient';
import ProjectCard from '../components/ProjectCard';
import { useFavorites } from '../context/FavoritesContext';

export default function HomeScreen({ navigation }) {
  const [projects, setProjects] = useState([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState('');
  const { favoriteIds, favoritesLoading, isFavorite, toggleFavorite } = useFavorites();

  const fetchProjects = useCallback(async () => {
    try {
      const { data, error: err } = await supabase
        .from('projects')
        .select('id, project_code, project_name, description, start_date, end_date, manager, status, budget')
        .order('project_name', { ascending: true });

      if (err) {
        throw err;
      }

      setProjects(data || []);
    } catch (fetchError) {
      setError('Failed to load projects. Please try again.');
      console.error(fetchError);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    fetchProjects();
  }, [fetchProjects]);

  const onRefresh = () => {
    setRefreshing(true);
    setError('');
    fetchProjects();
  };

  const favoriteProjects = favoriteIds
    .map((favoriteId) => projects.find((project) => String(project.id) === favoriteId))
    .filter(Boolean);

  const favoriteLookup = new Set(favoriteIds);
  const displayedProjects = [...projects].sort((a, b) => {
    const aIsFavorite = favoriteLookup.has(String(a.id));
    const bIsFavorite = favoriteLookup.has(String(b.id));

    if (aIsFavorite !== bIsFavorite) {
      return aIsFavorite ? -1 : 1;
    }

    return (a.project_name || '').localeCompare(b.project_name || '');
  });

  if (loading) {
    return (
      <SafeAreaView style={styles.container} edges={['top']}>
        <View style={styles.center}>
          <ActivityIndicator size="large" color="#2E7D32" />
          <Text style={styles.loadingText}>Loading projects...</Text>
        </View>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={styles.container} edges={['top']}>
      {!favoritesLoading && favoriteProjects.length > 0 ? (
        <View style={styles.favoritesPanel}>
          <View style={styles.favoritesHeader}>
            <Text style={styles.favoritesTitle}>Favourite Projects</Text>
            <Text style={styles.favoritesSubtitle}>Quick access to your saved projects</Text>
          </View>
          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            contentContainerStyle={styles.favoritesRow}
          >
            {favoriteProjects.map((project) => (
              <TouchableOpacity
                key={String(project.id)}
                style={styles.favoriteChip}
                activeOpacity={0.8}
                onPress={() => navigation.navigate('ProjectDetail', { project })}
              >
                <Text style={styles.favoriteChipIcon}>{'\u2605'}</Text>
                <Text style={styles.favoriteChipCode}>{project.project_code}</Text>
                <Text style={styles.favoriteChipName} numberOfLines={1}>
                  {project.project_name}
                </Text>
              </TouchableOpacity>
            ))}
          </ScrollView>
        </View>
      ) : null}

      <Text style={styles.resultCount}>
        {displayedProjects.length} project{displayedProjects.length !== 1 ? 's' : ''} available
      </Text>

      {error ? (
        <View style={styles.errorBanner}>
          <Text style={styles.errorText}>{error}</Text>
          <TouchableOpacity onPress={fetchProjects}>
            <Text style={styles.retryText}>Retry</Text>
          </TouchableOpacity>
        </View>
      ) : null}

      <FlatList
        data={displayedProjects}
        keyExtractor={(item) => String(item.id)}
        renderItem={({ item }) => (
          <ProjectCard
            project={item}
            isFavorite={isFavorite(item.id)}
            onToggleFavorite={toggleFavorite}
            onPress={() => navigation.navigate('ProjectDetail', { project: item })}
          />
        )}
        contentContainerStyle={displayedProjects.length === 0 ? styles.emptyContainer : styles.listContent}
        ListEmptyComponent={(
          <View style={styles.emptyState}>
            <Text style={styles.emptyTitle}>No projects found</Text>
            <Text style={styles.emptySubtitle}>Pull down to refresh.</Text>
          </View>
        )}
        refreshControl={(
          <RefreshControl
            refreshing={refreshing}
            onRefresh={onRefresh}
            colors={['#2E7D32']}
          />
        )}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#F5F5F5' },
  center: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
    backgroundColor: '#F5F5F5',
  },
  loadingText: { marginTop: 12, color: '#2E7D32', fontSize: 15 },
  favoritesPanel: {
    backgroundColor: '#FFF8E1',
    paddingVertical: 12,
    borderBottomWidth: 1,
    borderBottomColor: '#F0E0B2',
  },
  favoritesHeader: {
    paddingHorizontal: 16,
    marginBottom: 10,
  },
  favoritesTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: '#5D4037',
  },
  favoritesSubtitle: {
    fontSize: 12,
    color: '#8D6E63',
    marginTop: 2,
  },
  favoritesRow: {
    paddingHorizontal: 16,
    gap: 10,
  },
  favoriteChip: {
    width: 148,
    backgroundColor: '#FFFFFF',
    borderRadius: 14,
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderWidth: 1,
    borderColor: '#F1D99A',
  },
  favoriteChipIcon: {
    fontSize: 16,
    color: '#F9A825',
    marginBottom: 8,
  },
  favoriteChipCode: {
    fontSize: 11,
    fontWeight: '700',
    color: '#2E7D32',
    marginBottom: 4,
    textTransform: 'uppercase',
  },
  favoriteChipName: {
    fontSize: 14,
    fontWeight: '600',
    color: '#3E2723',
  },
  resultCount: {
    paddingHorizontal: 16,
    paddingVertical: 8,
    fontSize: 13,
    color: '#757575',
    backgroundColor: '#FAFAFA',
  },
  errorBanner: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: '#FFEBEE',
    paddingHorizontal: 16,
    paddingVertical: 10,
  },
  errorText: { color: '#C62828', fontSize: 14, flex: 1 },
  retryText: { color: '#C62828', fontSize: 14, fontWeight: '700', marginLeft: 12 },
  listContent: { paddingHorizontal: 12, paddingTop: 8, paddingBottom: 24 },
  emptyContainer: { flex: 1, justifyContent: 'center' },
  emptyState: { alignItems: 'center', paddingVertical: 40 },
  emptyTitle: { fontSize: 17, fontWeight: '700', color: '#424242', marginBottom: 6 },
  emptySubtitle: { fontSize: 14, color: '#9E9E9E', textAlign: 'center' },
});
