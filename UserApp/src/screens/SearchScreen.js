import { useState, useCallback } from 'react';
import {
  View,
  Text,
  TextInput,
  FlatList,
  TouchableOpacity,
  StyleSheet,
  ActivityIndicator,
  SafeAreaView,
} from 'react-native';
import { supabase } from '../config/supabaseClient';
import ProjectCard from '../components/ProjectCard';
import { useFavorites } from '../context/FavoritesContext';
import { filterProjectsByDateRange } from '../utils/dateUtils';

const STATUS_OPTIONS = ['All', 'Active', 'Completed', 'On Hold'];

export default function SearchScreen({ navigation }) {
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('All');
  const [dateFrom, setDateFrom] = useState('');
  const [dateTo, setDateTo] = useState('');
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const [hasSearched, setHasSearched] = useState(false);
  const [showFilters, setShowFilters] = useState(false);
  const [error, setError] = useState('');
  const { favoriteIds, isFavorite, toggleFavorite } = useFavorites();

  const runSearch = useCallback(async () => {
    setLoading(true);
    setError('');
    setHasSearched(true);

    try {
      let supabaseQuery = supabase
        .from('projects')
        .select('id, project_code, project_name, description, start_date, end_date, manager, status, budget')
        .order('project_name', { ascending: true });

      if (query.trim()) {
        const searchValue = query.trim();
        supabaseQuery = supabaseQuery.or(
          `project_name.ilike.%${searchValue}%,project_code.ilike.%${searchValue}%,manager.ilike.%${searchValue}%,description.ilike.%${searchValue}%`
        );
      }

      if (statusFilter !== 'All') {
        supabaseQuery = supabaseQuery.eq('status', statusFilter);
      }

      const { data, error: err } = await supabaseQuery;
      if (err) {
        throw err;
      }

      const favoriteLookup = new Set(favoriteIds);
      const filteredResults = filterProjectsByDateRange(data || [], dateFrom, dateTo);
      filteredResults.sort((a, b) => {
        const aIsFavorite = favoriteLookup.has(String(a.id));
        const bIsFavorite = favoriteLookup.has(String(b.id));

        if (aIsFavorite !== bIsFavorite) {
          return aIsFavorite ? -1 : 1;
        }

        return (a.project_name || '').localeCompare(b.project_name || '');
      });

      setResults(filteredResults);
    } catch (searchError) {
      setError('Search failed. Please try again.');
      console.error(searchError);
    } finally {
      setLoading(false);
    }
  }, [query, statusFilter, dateFrom, dateTo, favoriteIds]);

  const clearFilters = () => {
    setQuery('');
    setStatusFilter('All');
    setDateFrom('');
    setDateTo('');
    setResults([]);
    setHasSearched(false);
    setShowFilters(false);
  };

  const activeFilterCount = [
    statusFilter !== 'All',
    dateFrom !== '',
    dateTo !== '',
  ].filter(Boolean).length;

  return (
    <SafeAreaView style={styles.container} edges={['top']}>
      <View style={styles.searchRow}>
        <TextInput
          style={styles.searchInput}
          placeholder="Search by name, code, manager..."
          placeholderTextColor="#9E9E9E"
          value={query}
          onChangeText={setQuery}
          returnKeyType="search"
          onSubmitEditing={runSearch}
        />
        <TouchableOpacity
          style={[styles.searchBtn, (query.trim() || hasSearched) && styles.searchBtnActive]}
          onPress={runSearch}
        >
          <Text style={[styles.searchBtnText, (query.trim() || hasSearched) && styles.searchBtnTextActive]}>
            {'\u2315'}
          </Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.filterToggle, showFilters && styles.filterToggleActive]}
          onPress={() => setShowFilters((value) => !value)}
        >
          <Text style={[styles.filterToggleText, showFilters && styles.filterToggleTextActive]}>
            {'\u2699'}{activeFilterCount > 0 ? ` ${activeFilterCount}` : ''}
          </Text>
        </TouchableOpacity>
      </View>

      {showFilters ? (
        <View style={styles.filterPanel}>
          <Text style={styles.filterLabel}>Status</Text>
          <View style={styles.chipRow}>
            {STATUS_OPTIONS.map((status) => (
              <TouchableOpacity
                key={status}
                style={[styles.chip, statusFilter === status && styles.chipActive]}
                onPress={() => setStatusFilter(status)}
              >
                <Text style={[styles.chipText, statusFilter === status && styles.chipTextActive]}>
                  {status}
                </Text>
              </TouchableOpacity>
            ))}
          </View>

          <Text style={styles.filterLabel}>Date Range (DD/MM/YYYY)</Text>
          <View style={styles.dateRow}>
            <TextInput
              style={[styles.filterInput, styles.dateInput]}
              placeholder="From"
              placeholderTextColor="#9E9E9E"
              value={dateFrom}
              onChangeText={setDateFrom}
            />
            <Text style={styles.dateSep}>{'->'}</Text>
            <TextInput
              style={[styles.filterInput, styles.dateInput]}
              placeholder="To"
              placeholderTextColor="#9E9E9E"
              value={dateTo}
              onChangeText={setDateTo}
            />
          </View>

          <View style={styles.filterActions}>
            <TouchableOpacity style={styles.clearBtn} onPress={clearFilters}>
              <Text style={styles.clearBtnText}>Clear</Text>
            </TouchableOpacity>
            <TouchableOpacity style={styles.applyBtn} onPress={runSearch}>
              <Text style={styles.applyBtnText}>Apply Filters</Text>
            </TouchableOpacity>
          </View>
        </View>
      ) : null}

      {error ? (
        <View style={styles.errorBanner}>
          <Text style={styles.errorText}>{error}</Text>
          <TouchableOpacity onPress={runSearch}>
            <Text style={styles.retryText}>Retry</Text>
          </TouchableOpacity>
        </View>
      ) : null}

      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator size="large" color="#2E7D32" />
          <Text style={styles.loadingText}>Searching...</Text>
        </View>
      ) : hasSearched ? (
        <>
          <Text style={styles.resultCount}>
            {results.length} result{results.length !== 1 ? 's' : ''} found
          </Text>
          <FlatList
            data={results}
            keyExtractor={(item) => String(item.id)}
            renderItem={({ item }) => (
              <ProjectCard
                project={item}
                isFavorite={isFavorite(item.id)}
                onToggleFavorite={toggleFavorite}
                onPress={() => navigation.navigate('ProjectDetail', { project: item })}
              />
            )}
            contentContainerStyle={results.length === 0 ? styles.emptyContainer : styles.listContent}
            ListEmptyComponent={(
              <View style={styles.emptyState}>
                <Text style={styles.emptyEmoji}>{'\u2315'}</Text>
                <Text style={styles.emptyTitle}>No results found</Text>
                <Text style={styles.emptySubtitle}>Try different keywords or adjust your filters.</Text>
              </View>
            )}
          />
        </>
      ) : (
        <View style={styles.emptyState}>
          <Text style={styles.emptyEmoji}>{'\u2315'}</Text>
          <Text style={styles.emptyTitle}>Search Projects</Text>
          <Text style={styles.emptySubtitle}>
            Enter a project name, code, or manager name and tap the search icon.
          </Text>
        </View>
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#F5F5F5' },
  center: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
  },
  loadingText: { marginTop: 12, color: '#2E7D32', fontSize: 15 },
  searchRow: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: '#FFFFFF',
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderBottomWidth: 1,
    borderBottomColor: '#E0E0E0',
  },
  searchInput: {
    flex: 1,
    backgroundColor: '#F5F5F5',
    borderRadius: 10,
    paddingHorizontal: 14,
    paddingVertical: 9,
    fontSize: 15,
    color: '#212121',
  },
  searchBtn: {
    marginLeft: 8,
    backgroundColor: '#F5F5F5',
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 9,
  },
  searchBtnActive: { backgroundColor: '#2E7D32' },
  searchBtnText: { fontSize: 16, color: '#616161' },
  searchBtnTextActive: { color: '#FFFFFF' },
  filterToggle: {
    marginLeft: 6,
    backgroundColor: '#F5F5F5',
    borderRadius: 10,
    paddingHorizontal: 10,
    paddingVertical: 9,
  },
  filterToggleActive: { backgroundColor: '#2E7D32' },
  filterToggleText: { fontSize: 16, color: '#757575' },
  filterToggleTextActive: { color: '#FFFFFF' },
  filterPanel: {
    backgroundColor: '#FFFFFF',
    paddingHorizontal: 16,
    paddingVertical: 12,
    borderBottomWidth: 1,
    borderBottomColor: '#E0E0E0',
  },
  filterLabel: {
    fontSize: 12,
    color: '#757575',
    fontWeight: '600',
    textTransform: 'uppercase',
    letterSpacing: 0.8,
    marginBottom: 8,
    marginTop: 8,
  },
  chipRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: {
    paddingHorizontal: 14,
    paddingVertical: 6,
    borderRadius: 20,
    backgroundColor: '#F5F5F5',
    borderWidth: 1,
    borderColor: '#E0E0E0',
  },
  chipActive: { backgroundColor: '#2E7D32', borderColor: '#2E7D32' },
  chipText: { fontSize: 13, color: '#616161' },
  chipTextActive: { color: '#FFFFFF', fontWeight: '600' },
  dateRow: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  dateSep: { color: '#9E9E9E', fontSize: 16 },
  dateInput: { flex: 1 },
  filterInput: {
    backgroundColor: '#F5F5F5',
    borderRadius: 10,
    paddingHorizontal: 14,
    paddingVertical: 9,
    fontSize: 14,
    color: '#212121',
  },
  filterActions: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    marginTop: 12,
    gap: 12,
  },
  clearBtn: {
    paddingHorizontal: 18,
    paddingVertical: 9,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: '#E0E0E0',
  },
  clearBtnText: { color: '#757575', fontSize: 14, fontWeight: '600' },
  applyBtn: {
    backgroundColor: '#2E7D32',
    paddingHorizontal: 18,
    paddingVertical: 9,
    borderRadius: 20,
  },
  applyBtnText: { color: '#FFFFFF', fontSize: 14, fontWeight: '700' },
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
  emptyContainer: { flex: 1 },
  emptyState: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
    paddingVertical: 60,
  },
  emptyEmoji: { fontSize: 48, marginBottom: 16, color: '#2E7D32' },
  emptyTitle: { fontSize: 18, fontWeight: '700', color: '#424242', marginBottom: 8 },
  emptySubtitle: {
    fontSize: 14,
    color: '#9E9E9E',
    textAlign: 'center',
    paddingHorizontal: 40,
    lineHeight: 20,
  },
});
