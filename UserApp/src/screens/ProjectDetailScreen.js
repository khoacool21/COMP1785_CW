import { useCallback, useEffect, useState } from 'react';
import {
  View,
  Text,
  TouchableOpacity,
  FlatList,
  StyleSheet,
  ActivityIndicator,
  RefreshControl,
} from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { supabase } from '../config/supabaseClient';
import { useAuth } from '../navigation/AuthContext';
import { useFavorites } from '../context/FavoritesContext';
import { getExpenseStatusStyle } from '../utils/expenseOptions';

const STATUS_COLORS = {
  Active: { bg: '#E8F5E9', text: '#2E7D32' },
  Completed: { bg: '#E3F2FD', text: '#1565C0' },
  'On Hold': { bg: '#FFF3E0', text: '#E65100' },
  Pending: { bg: '#FFFDE7', text: '#F9A825' },
};

const CURRENCY_SYMBOL = {
  GBP: '\u00A3',
  USD: '$',
  EUR: '\u20AC',
  AUD: 'A$',
  CAD: 'C$',
};

function getStatusStyle(status) {
  return STATUS_COLORS[status] || { bg: '#F5F5F5', text: '#757575' };
}

function formatDate(value) {
  return value || '-';
}

function formatMoney(value, currency = 'GBP') {
  const symbol = CURRENCY_SYMBOL[currency] || currency || '\u00A3';
  const amount = Number(value || 0);
  const sign = amount < 0 ? '-' : '';
  return `${sign}${symbol}${Math.abs(amount).toLocaleString('en-GB', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

function ExpenseRow({ item, editable, onPress }) {
  const statusStyle = getExpenseStatusStyle(item.payment_status);

  return (
    <TouchableOpacity
      style={[styles.expenseRow, editable && styles.expenseRowEditable]}
      disabled={!editable}
      activeOpacity={0.72}
      onPress={onPress}
    >
      <View style={styles.expenseLeft}>
        <Text style={styles.expenseType}>{item.expense_type}</Text>
        {item.expense_code ? (
          <Text style={styles.expenseCode}>Expense ID: {item.expense_code}</Text>
        ) : null}
        <Text style={styles.expenseMeta}>
          {formatDate(item.expense_date)}
          {item.claimant ? ` - ${item.claimant}` : ''}
        </Text>
        {item.description ? (
          <Text style={styles.expenseDesc} numberOfLines={1}>{item.description}</Text>
        ) : null}
      </View>
      <View style={styles.expenseRight}>
        <Text style={styles.expenseAmount}>{formatMoney(item.amount, item.currency)}</Text>
        <View style={[styles.badge, { backgroundColor: statusStyle.bg }]}>
          <Text style={[styles.badgeText, { color: statusStyle.text }]}>
            {item.payment_status}
          </Text>
        </View>
      </View>
    </TouchableOpacity>
  );
}

export default function ProjectDetailScreen({ route, navigation }) {
  const { project } = route.params;
  const { isAdmin, canEditExpense } = useAuth();
  const { isFavorite, toggleFavorite } = useFavorites();
  const [expenses, setExpenses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState('');

  const projectStatusStyle = getStatusStyle(project.status);
  const projectIsFavorite = isFavorite(project.id);

  const fetchExpenses = useCallback(async () => {
    try {
      const { data, error: fetchError } = await supabase
        .from('expenses')
        .select('id, expense_code, expense_date, amount, currency, expense_type, payment_method, claimant, payment_status, description, location')
        .eq('project_id', project.id)
        .order('expense_date', { ascending: false });

      if (fetchError) {
        throw fetchError;
      }

      setExpenses(data || []);
    } catch (fetchError) {
      setError('Failed to load expenses.');
      console.error(fetchError);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [project.id]);

  useEffect(() => {
    fetchExpenses();
  }, [fetchExpenses]);

  useFocusEffect(useCallback(() => {
    fetchExpenses();
  }, [fetchExpenses]));

  const onRefresh = () => {
    setRefreshing(true);
    setError('');
    fetchExpenses();
  };

  const totalSpent = expenses.reduce((sum, expense) => sum + Number(expense.amount), 0);
  const budget = Number(project.budget) || 0;
  const remaining = budget - totalSpent;
  const budgetUsedPercent = budget > 0 ? Math.min((totalSpent / budget) * 100, 100) : 0;

  const renderExpense = ({ item }) => {
    const editable = canEditExpense(item);

    return (
      <ExpenseRow
        item={item}
        editable={editable}
        onPress={() => navigation.navigate('AddExpense', {
          projectId: project.id,
          projectName: project.project_name,
          expense: item,
        })}
      />
    );
  };

  const renderEmptyState = () => (
    <View style={styles.emptyState}>
      <Text style={styles.emptyEmoji}>{'\u25A6'}</Text>
      <Text style={styles.emptyTitle}>No expenses yet</Text>
      <Text style={styles.emptySubtitle}>Be the first to add an expense for this project.</Text>
    </View>
  );

  return (
    <View style={styles.container}>
      <View style={styles.header}>
        <View style={styles.headerTop}>
          <Text style={styles.projectCode}>{project.project_code}</Text>
          <View style={[styles.badge, { backgroundColor: projectStatusStyle.bg }]}>
            <Text style={[styles.badgeText, { color: projectStatusStyle.text }]}>
              {project.status}
            </Text>
          </View>
        </View>

        <Text style={styles.projectName}>{project.project_name}</Text>

        <TouchableOpacity
          style={[styles.favoriteButton, projectIsFavorite && styles.favoriteButtonActive]}
          activeOpacity={0.8}
          onPress={() => toggleFavorite(project.id)}
        >
          <Text style={[styles.favoriteButtonIcon, projectIsFavorite && styles.favoriteButtonIconActive]}>
            {projectIsFavorite ? '\u2605' : '\u2606'}
          </Text>
          <Text style={[styles.favoriteButtonText, projectIsFavorite && styles.favoriteButtonTextActive]}>
            {projectIsFavorite ? 'Saved to favourites' : 'Save to favourites'}
          </Text>
        </TouchableOpacity>

        {project.description ? (
          <Text style={styles.projectDesc}>{project.description}</Text>
        ) : null}

        <View style={styles.metaRow}>
          <View style={styles.metaItem}>
            <Text style={styles.metaLabel}>Manager</Text>
            <Text style={styles.metaValue}>{project.manager || '-'}</Text>
          </View>
          <View style={styles.metaItem}>
            <Text style={styles.metaLabel}>Period</Text>
            <Text style={styles.metaValue}>
              {formatDate(project.start_date)} -> {formatDate(project.end_date)}
            </Text>
          </View>
        </View>

        <View style={styles.budgetCard}>
          <View style={styles.budgetRow}>
            <View style={styles.budgetItem}>
              <Text style={styles.budgetLabel}>Budget</Text>
              <Text style={styles.budgetValue}>{formatMoney(budget)}</Text>
            </View>
            <View style={styles.budgetDivider} />
            <View style={styles.budgetItem}>
              <Text style={styles.budgetLabel}>Spent</Text>
              <Text style={[styles.budgetValue, styles.spentValue]}>{formatMoney(totalSpent)}</Text>
            </View>
            <View style={styles.budgetDivider} />
            <View style={styles.budgetItem}>
              <Text style={styles.budgetLabel}>Remaining</Text>
              <Text style={[styles.budgetValue, remaining >= 0 ? styles.positiveValue : styles.negativeValue]}>
                {formatMoney(remaining)}
              </Text>
            </View>
          </View>

          <View style={styles.progressTrack}>
            <View
              style={[
                styles.progressFill,
                {
                  width: `${budgetUsedPercent}%`,
                  backgroundColor: totalSpent > budget ? '#C62828' : '#2E7D32',
                },
              ]}
            />
          </View>
          <Text style={styles.progressLabel}>
            {budget > 0 ? `${((totalSpent / budget) * 100).toFixed(1)}% of budget used` : 'No budget set'}
          </Text>
        </View>
      </View>

      <View style={styles.expensesHeader}>
        <View>
          <Text style={styles.expensesTitle}>Expenses ({expenses.length})</Text>
          <Text style={styles.expensesSubtitle}>
            {isAdmin ? 'Tap any expense row to edit it' : 'Tap your own expense rows to edit them'}
          </Text>
        </View>
        <TouchableOpacity
          style={styles.addBtn}
          onPress={() => navigation.navigate('AddExpense', {
            projectId: project.id,
            projectName: project.project_name,
          })}
        >
          <Text style={styles.addBtnText}>+ Add Expense</Text>
        </TouchableOpacity>
      </View>

      {error ? (
        <View style={styles.errorBanner}>
          <Text style={styles.errorText}>{error}</Text>
          <TouchableOpacity onPress={fetchExpenses}>
            <Text style={styles.retryText}>Retry</Text>
          </TouchableOpacity>
        </View>
      ) : null}

      {loading ? (
        <View style={styles.loadingCenter}>
          <ActivityIndicator size="large" color="#2E7D32" />
        </View>
      ) : (
        <FlatList
          data={expenses}
          keyExtractor={(item) => String(item.id)}
          renderItem={renderExpense}
          ListEmptyComponent={renderEmptyState}
          contentContainerStyle={expenses.length === 0 ? styles.emptyContainer : styles.listContent}
          refreshControl={(
            <RefreshControl refreshing={refreshing} onRefresh={onRefresh} colors={['#2E7D32']} />
          )}
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#F5F5F5' },
  loadingCenter: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  header: {
    backgroundColor: '#FFFFFF',
    paddingHorizontal: 16,
    paddingTop: 16,
    paddingBottom: 12,
    borderBottomWidth: 1,
    borderBottomColor: '#E0E0E0',
  },
  headerTop: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 6,
  },
  projectCode: {
    fontSize: 12,
    fontWeight: '700',
    color: '#2E7D32',
    textTransform: 'uppercase',
    letterSpacing: 0.5,
  },
  badge: { paddingHorizontal: 10, paddingVertical: 3, borderRadius: 12 },
  badgeText: { fontSize: 11, fontWeight: '700' },
  projectName: { fontSize: 20, fontWeight: '700', color: '#212121', marginBottom: 8 },
  favoriteButton: {
    flexDirection: 'row',
    alignItems: 'center',
    alignSelf: 'flex-start',
    backgroundColor: '#F5F5F5',
    borderRadius: 20,
    paddingHorizontal: 12,
    paddingVertical: 7,
    marginBottom: 10,
  },
  favoriteButtonActive: {
    backgroundColor: '#FFF8E1',
  },
  favoriteButtonIcon: {
    fontSize: 16,
    color: '#9E9E9E',
    marginRight: 6,
  },
  favoriteButtonIconActive: {
    color: '#F9A825',
  },
  favoriteButtonText: {
    fontSize: 13,
    color: '#616161',
    fontWeight: '600',
  },
  favoriteButtonTextActive: {
    color: '#8D6E63',
  },
  projectDesc: { fontSize: 13, color: '#757575', lineHeight: 18, marginBottom: 10 },
  metaRow: { flexDirection: 'row', gap: 20, marginBottom: 12 },
  metaItem: {},
  metaLabel: { fontSize: 11, color: '#9E9E9E', marginBottom: 2 },
  metaValue: { fontSize: 13, color: '#424242', fontWeight: '500' },
  budgetCard: {
    backgroundColor: '#FAFAFA',
    borderRadius: 12,
    padding: 14,
    borderWidth: 1,
    borderColor: '#E0E0E0',
  },
  budgetRow: { flexDirection: 'row', justifyContent: 'space-between' },
  budgetItem: { flex: 1, alignItems: 'center' },
  budgetDivider: { width: 1, backgroundColor: '#E0E0E0', marginHorizontal: 4 },
  budgetLabel: { fontSize: 11, color: '#9E9E9E', marginBottom: 4 },
  budgetValue: { fontSize: 14, fontWeight: '700', color: '#212121' },
  spentValue: { color: '#C62828' },
  positiveValue: { color: '#2E7D32' },
  negativeValue: { color: '#C62828' },
  progressTrack: {
    height: 6,
    backgroundColor: '#E0E0E0',
    borderRadius: 3,
    marginTop: 12,
  },
  progressFill: { height: 6, borderRadius: 3 },
  progressLabel: { fontSize: 11, color: '#9E9E9E', textAlign: 'center', marginTop: 6 },
  expensesHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: 16,
    paddingVertical: 12,
    backgroundColor: '#FAFAFA',
    borderBottomWidth: 1,
    borderBottomColor: '#E0E0E0',
  },
  expensesTitle: { fontSize: 14, fontWeight: '700', color: '#424242' },
  expensesSubtitle: { fontSize: 12, color: '#757575', marginTop: 2 },
  addBtn: {
    backgroundColor: '#2E7D32',
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderRadius: 20,
  },
  addBtnText: { color: '#FFFFFF', fontSize: 13, fontWeight: '700' },
  expenseRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: '#FFFFFF',
    paddingHorizontal: 16,
    paddingVertical: 12,
    borderBottomWidth: 1,
    borderBottomColor: '#F0F0F0',
  },
  expenseRowEditable: {
    borderLeftWidth: 3,
    borderLeftColor: '#2E7D32',
  },
  expenseLeft: { flex: 1, marginRight: 12 },
  expenseType: { fontSize: 14, fontWeight: '600', color: '#212121', marginBottom: 2 },
  expenseCode: { fontSize: 12, color: '#616161', marginBottom: 2 },
  expenseMeta: { fontSize: 12, color: '#9E9E9E', marginBottom: 2 },
  expenseDesc: { fontSize: 12, color: '#757575', fontStyle: 'italic' },
  expenseRight: { alignItems: 'flex-end' },
  expenseAmount: { fontSize: 15, fontWeight: '700', color: '#212121', marginBottom: 4 },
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
  emptyContainer: { flex: 1 },
  emptyState: { alignItems: 'center', paddingVertical: 40 },
  emptyEmoji: { fontSize: 40, marginBottom: 12, color: '#2E7D32' },
  emptyTitle: { fontSize: 17, fontWeight: '700', color: '#424242', marginBottom: 6 },
  emptySubtitle: { fontSize: 14, color: '#9E9E9E', textAlign: 'center', paddingHorizontal: 40 },
  listContent: { paddingBottom: 32 },
});
