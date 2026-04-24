import React from 'react';
import { View, Text, TouchableOpacity, StyleSheet } from 'react-native';

// ── Status badge colours (mirrors the Admin app's ExpenseAdapter) ──────────
const STATUS_COLORS = {
  Active:    { bg: '#E8F5E9', text: '#2E7D32' },
  Completed: { bg: '#E3F2FD', text: '#1565C0' },
  'On Hold': { bg: '#FFF3E0', text: '#E65100' },
  Pending:   { bg: '#FFFDE7', text: '#F9A825' },
  Approved:  { bg: '#E8F5E9', text: '#2E7D32' },
  Rejected:  { bg: '#FFEBEE', text: '#C62828' },
  Paid:      { bg: '#E8F5E9', text: '#2E7D32' },
};

const getStatusStyle = (status) => {
  const c = STATUS_COLORS[status] || { bg: '#F5F5F5', text: '#757575' };
  return { backgroundColor: c.bg, color: c.text };
};

const formatBudget = (budget) => {
  if (budget == null) return '—';
  return `£${Number(budget).toLocaleString('en-GB', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
};

// ── Truncate description to ~2 lines ──────────────────────────────────────
const truncate = (str, maxLen = 90) => {
  if (!str) return '';
  return str.length > maxLen ? str.slice(0, maxLen).trimEnd() + '…' : str;
};

export default function ProjectCard({ project, onPress, isFavorite = false, onToggleFavorite }) {
  const statusStyle = getStatusStyle(project.status);

  return (
    <TouchableOpacity
      style={styles.card}
      onPress={onPress}
      activeOpacity={0.72}
    >
      {/* ── Header row ─────────────────────────────────────────────────── */}
      <View style={styles.header}>
        <Text style={styles.code}>{project.project_code}</Text>
        <View style={styles.headerRight}>
          {onToggleFavorite ? (
            <TouchableOpacity
              style={[styles.favoriteButton, isFavorite && styles.favoriteButtonActive]}
              activeOpacity={0.8}
              accessibilityRole="button"
              accessibilityLabel={isFavorite ? 'Remove from favourites' : 'Add to favourites'}
              onPress={(event) => {
                event.stopPropagation?.();
                onToggleFavorite(project.id);
              }}
            >
              <Text style={[styles.favoriteIcon, isFavorite && styles.favoriteIconActive]}>
                {isFavorite ? '\u2605' : '\u2606'}
              </Text>
            </TouchableOpacity>
          ) : null}
          <View style={[styles.badge, { backgroundColor: statusStyle.backgroundColor }]}>
            <Text style={[styles.badgeText, { color: statusStyle.color }]}>
              {project.status}
            </Text>
          </View>
        </View>
      </View>

      {/* ── Name ───────────────────────────────────────────────────────── */}
      <Text style={styles.name} numberOfLines={2}>
        {project.project_name}
      </Text>

      {/* ── Description ────────────────────────────────────────────────── */}
      {project.description ? (
        <Text style={styles.description} numberOfLines={2}>
          {truncate(project.description)}
        </Text>
      ) : null}

      {/* ── Footer row ─────────────────────────────────────────────────── */}
      <View style={styles.footer}>
        {/* Manager */}
        <View style={styles.footerItem}>
          <Text style={styles.footerLabel}>👤 Manager</Text>
          <Text style={styles.footerValue}>{project.manager || '—'}</Text>
        </View>

        {/* Budget */}
        <View style={styles.footerItem}>
          <Text style={styles.footerLabel}>💷 Budget</Text>
          <Text style={styles.budgetValue}>{formatBudget(project.budget)}</Text>
        </View>
      </View>

      {/* ── Date range ─────────────────────────────────────────────────── */}
      <View style={styles.dateRow}>
        <Text style={styles.dateText}>
          📅 {project.start_date} → {project.end_date}
        </Text>
      </View>
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: '#FFFFFF',
    borderRadius: 14,
    padding: 16,
    marginBottom: 10,
    // iOS-like shadow
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.10,
    shadowRadius: 6,
    elevation: 3,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: 8,
  },
  headerRight: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  code: {
    fontSize: 12,
    fontWeight: '700',
    color: '#2E7D32',
    letterSpacing: 0.5,
    textTransform: 'uppercase',
  },
  favoriteButton: {
    width: 32,
    height: 32,
    borderRadius: 16,
    backgroundColor: '#F5F5F5',
    alignItems: 'center',
    justifyContent: 'center',
  },
  favoriteButtonActive: {
    backgroundColor: '#FFF8E1',
  },
  favoriteIcon: {
    fontSize: 18,
    color: '#9E9E9E',
  },
  favoriteIconActive: {
    color: '#F9A825',
  },
  badge: {
    paddingHorizontal: 10,
    paddingVertical: 3,
    borderRadius: 12,
  },
  badgeText: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 0.4,
  },
  name: {
    fontSize: 16,
    fontWeight: '700',
    color: '#212121',
    marginBottom: 4,
  },
  description: {
    fontSize: 13,
    color: '#757575',
    lineHeight: 18,
    marginBottom: 10,
  },
  footer: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    marginBottom: 8,
  },
  footerItem: {},
  footerLabel: {
    fontSize: 11,
    color: '#9E9E9E',
    marginBottom: 2,
  },
  footerValue: {
    fontSize: 13,
    color: '#424242',
    fontWeight: '500',
  },
  budgetValue: {
    fontSize: 13,
    color: '#1565C0',
    fontWeight: '700',
  },
  dateRow: {
    borderTopWidth: 1,
    borderTopColor: '#F0F0F0',
    paddingTop: 8,
  },
  dateText: {
    fontSize: 12,
    color: '#9E9E9E',
  },
});
