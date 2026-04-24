import { useEffect, useRef, useState } from 'react';
import {
  View, Text, TextInput, TouchableOpacity,
  ScrollView, StyleSheet, Alert, ActivityIndicator,
  Modal, FlatList, Pressable,
} from 'react-native';
import { supabase } from '../config/supabaseClient';
import { useAuth } from '../navigation/AuthContext';
import {
  CURRENCIES,
  EXPENSE_TYPES,
  PAYMENT_METHODS,
  PAYMENT_STATUSES,
  buildLegacySafeOptions,
  normalizeExpenseCode,
} from '../utils/expenseOptions';

function DropdownField({ label, value, options, onSelect, required }) {
  const [open, setOpen] = useState(false);

  return (
    <View style={styles.field}>
      <Text style={styles.label}>
        {label}{required ? ' *' : ''}
      </Text>
      <TouchableOpacity
        style={[styles.dropdown, open && styles.dropdownOpen]}
        onPress={() => setOpen(true)}
        activeOpacity={0.7}
      >
        <Text style={[styles.dropdownText, !value && styles.dropdownPlaceholder]}>
          {value || '- Select -'}
        </Text>
        <Text style={styles.dropdownChevron}>▼</Text>
      </TouchableOpacity>

      <Modal
        visible={open}
        transparent
        animationType="slide"
        onRequestClose={() => setOpen(false)}
      >
        <Pressable style={styles.modalOverlay} onPress={() => setOpen(false)}>
          <View style={styles.modalSheet}>
            <View style={styles.modalHandle} />
            <Text style={styles.modalTitle}>{label}</Text>
            <FlatList
              data={options}
              keyExtractor={(item) => item}
              ItemSeparatorComponent={() => <View style={styles.separator} />}
              renderItem={({ item }) => (
                <TouchableOpacity
                  style={[styles.option, item === value && styles.optionSelected]}
                  onPress={() => {
                    onSelect(item);
                    setOpen(false);
                  }}
                >
                  <Text
                    style={[
                      styles.optionText,
                      item === value && styles.optionTextSelected,
                    ]}
                  >
                    {item}
                  </Text>
                  {item === value && <Text style={styles.checkmark}>✓</Text>}
                </TouchableOpacity>
              )}
              style={styles.optionList}
              ListEmptyComponent={<Text style={styles.emptyText}>No options available</Text>}
            />
          </View>
        </Pressable>
      </Modal>
    </View>
  );
}

function isValidDate(value) {
  const parts = value.trim().split('/');
  return parts.length === 3 && parts.every((part) => !isNaN(part));
}

export default function AddExpenseScreen({ route, navigation }) {
  const { projectId, projectName, expense } = route.params;
  const { canEditExpense, displayEmail, displayName, isAdmin } = useAuth();
  const isEditMode = !!expense;
  const isEditableByCurrentUser = !isEditMode || canEditExpense(expense);
  const claimantAutofilled = useRef(false);
  const defaultClaimant = [displayName, displayEmail].find(
    (value) => value && value !== 'Unknown User' && value !== 'No email available'
  ) || '';

  const [expenseCode, setExpenseCode] = useState('');
  const [amount, setAmount] = useState('');
  const [currency, setCurrency] = useState('GBP');
  const [expenseType, setExpenseType] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('');
  const [paymentStatus, setPaymentStatus] = useState('Pending');
  const [claimant, setClaimant] = useState('');
  const [description, setDescription] = useState('');
  const [location, setLocation] = useState('');
  const [expenseDate, setExpenseDate] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const expenseTypeOptions = buildLegacySafeOptions(EXPENSE_TYPES, expense?.expense_type);
  const paymentMethodOptions = buildLegacySafeOptions(PAYMENT_METHODS, expense?.payment_method);
  const paymentStatusOptions = buildLegacySafeOptions(PAYMENT_STATUSES, expense?.payment_status);

  useEffect(() => {
    if (!expense) {
      return;
    }

    setExpenseCode(expense.expense_code || '');
    setAmount(String(expense.amount ?? ''));
    setCurrency(expense.currency || 'GBP');
    setExpenseType(expense.expense_type || '');
    setPaymentMethod(expense.payment_method || '');
    setPaymentStatus(expense.payment_status || 'Pending');
    setClaimant(expense.claimant || '');
    setDescription(expense.description || '');
    setLocation(expense.location || '');
    setExpenseDate(expense.expense_date || '');
  }, [expense]);

  useEffect(() => {
    if (expense || claimantAutofilled.current || !defaultClaimant) {
      return;
    }

    setClaimant(defaultClaimant);
    claimantAutofilled.current = true;
  }, [defaultClaimant, expense]);

  useEffect(() => {
    if (!isEditMode || isEditableByCurrentUser) {
      return;
    }

    Alert.alert('Access Denied', 'You can only edit expenses claimed under your own account.', [
      { text: 'OK', onPress: () => navigation.goBack() },
    ]);
  }, [isEditMode, isEditableByCurrentUser, navigation]);

  const validate = () => {
    if (!normalizeExpenseCode(expenseCode)) {
      Alert.alert('Validation Error', 'Please enter the coursework Expense ID.');
      return false;
    }
    if (!amount.trim() || isNaN(parseFloat(amount)) || parseFloat(amount) <= 0) {
      Alert.alert('Validation Error', 'Please enter a valid positive amount.');
      return false;
    }
    if (!expenseDate.trim()) {
      Alert.alert('Validation Error', 'Please enter the expense date (DD/MM/YYYY).');
      return false;
    }
    if (!isValidDate(expenseDate)) {
      Alert.alert('Validation Error', 'Date must be in DD/MM/YYYY format.');
      return false;
    }
    if (!expenseType) {
      Alert.alert('Validation Error', 'Please select an expense type.');
      return false;
    }
    if (!paymentMethod) {
      Alert.alert('Validation Error', 'Please select a payment method.');
      return false;
    }
    return true;
  };

  const handleSubmit = async () => {
    if (!validate()) return;
    if (isEditMode && !isEditableByCurrentUser) return;

    setSubmitting(true);
    try {
      const normalizedExpenseCode = normalizeExpenseCode(expenseCode);
      const resolvedClaimant = claimant.trim() || expense?.claimant || defaultClaimant;
      const payload = {
        project_id: projectId,
        expense_code: normalizedExpenseCode,
        expense_date: expenseDate.trim(),
        amount: parseFloat(amount),
        currency,
        expense_type: expenseType,
        payment_method: paymentMethod,
        claimant: resolvedClaimant,
        payment_status: paymentStatus,
        description: description.trim() || '',
        location: location.trim() || '',
      };

      const query = isEditMode
        ? supabase.from('expenses').update(payload).eq('id', expense.id)
        : supabase.from('expenses').insert(payload);
      const { error } = await query;

      if (error) throw error;

      Alert.alert(
        'Success',
        isEditMode
          ? `Expense updated in "${projectName}"!`
          : `Expense added to "${projectName}"!`,
        [{ text: 'OK', onPress: () => navigation.goBack() }],
      );
    } catch (e) {
      if (e?.code === '23505') {
        Alert.alert('Duplicate Expense ID', 'That Expense ID already exists. Please enter a unique value.');
      } else if (e?.code === '42703' || String(e?.message || '').includes('expense_code')) {
        Alert.alert('Supabase Setup Required', 'The Supabase expenses table still needs the expense_code column. Run the coursework SQL setup, then try again.');
      } else {
        Alert.alert('Error', e.message || `Failed to ${isEditMode ? 'update' : 'save'} expense. Please try again.`);
      }
    } finally {
      setSubmitting(false);
    }
  };

  if (submitting) {
    return (
      <View style={styles.loadingCenter}>
        <ActivityIndicator size="large" color="#2E7D32" />
        <Text style={styles.loadingText}>{isEditMode ? 'Updating expense...' : 'Saving expense...'}</Text>
      </View>
    );
  }

  return (
    <ScrollView style={styles.container} keyboardShouldPersistTaps="handled">
      <View style={styles.projectBadge}>
        <Text style={styles.projectBadgeLabel}>{isEditMode ? 'Editing expense in' : 'Adding expense to'}</Text>
        <Text style={styles.projectBadgeName}>{projectName}</Text>
      </View>

      <View style={styles.field}>
        <Text style={styles.label}>Expense ID *</Text>
        <TextInput
          style={styles.input}
          placeholder="e.g. EXP-001"
          placeholderTextColor="#BDBDBD"
          value={expenseCode}
          onChangeText={setExpenseCode}
          autoCapitalize="characters"
        />
      </View>

      <View style={styles.row}>
        <View style={styles.fieldFlex}>
          <Text style={styles.label}>Amount *</Text>
          <TextInput
            style={styles.input}
            placeholder="0.00"
            placeholderTextColor="#BDBDBD"
            keyboardType="decimal-pad"
            value={amount}
            onChangeText={setAmount}
          />
        </View>
        <View style={styles.fieldFlex}>
          <DropdownField
            label="Currency"
            value={currency}
            options={CURRENCIES}
            onSelect={setCurrency}
            required
          />
        </View>
      </View>

      <View style={styles.field}>
        <Text style={styles.label}>Expense Date * (DD/MM/YYYY)</Text>
        <TextInput
          style={styles.input}
          placeholder="14/04/2026"
          placeholderTextColor="#BDBDBD"
          value={expenseDate}
          onChangeText={setExpenseDate}
          maxLength={10}
        />
      </View>

      <DropdownField
        label="Expense Type"
        value={expenseType}
        options={expenseTypeOptions}
        onSelect={setExpenseType}
        required
      />

      <DropdownField
        label="Payment Method"
        value={paymentMethod}
        options={paymentMethodOptions}
        onSelect={setPaymentMethod}
        required
      />

      <DropdownField
        label="Payment Status"
        value={paymentStatus}
        options={paymentStatusOptions}
        onSelect={setPaymentStatus}
      />

      <View style={styles.field}>
        <Text style={styles.label}>Claimant Name</Text>
        <TextInput
          style={styles.input}
          placeholder="e.g. John Smith"
          placeholderTextColor="#BDBDBD"
          value={claimant}
          onChangeText={setClaimant}
          editable={isAdmin}
        />
        {!isAdmin ? (
          <Text style={styles.helpText}>Claimant is locked to your signed-in account.</Text>
        ) : null}
      </View>

      <View style={styles.field}>
        <Text style={styles.label}>Description</Text>
        <TextInput
          style={[styles.input, styles.textArea]}
          placeholder="Brief description of the expense..."
          placeholderTextColor="#BDBDBD"
          multiline
          numberOfLines={3}
          value={description}
          onChangeText={setDescription}
        />
      </View>

      <View style={styles.field}>
        <Text style={styles.label}>Location</Text>
        <TextInput
          style={styles.input}
          placeholder="e.g. London, UK"
          placeholderTextColor="#BDBDBD"
          value={location}
          onChangeText={setLocation}
        />
      </View>

      <TouchableOpacity
        style={styles.submitBtn}
        onPress={handleSubmit}
        activeOpacity={0.8}
      >
        <Text style={styles.submitBtnText}>{isEditMode ? 'Save Changes' : 'Save Expense'}</Text>
      </TouchableOpacity>

      <View style={styles.bottomPad} />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#F5F5F5' },
  loadingCenter: {
    flex: 1, justifyContent: 'center', alignItems: 'center', backgroundColor: '#F5F5F5',
  },
  loadingText: { marginTop: 12, color: '#2E7D32', fontSize: 15 },
  projectBadge: {
    backgroundColor: '#E8F5E9', margin: 16, padding: 14, borderRadius: 12,
  },
  projectBadgeLabel: { fontSize: 12, color: '#2E7D32', fontWeight: '600', marginBottom: 4 },
  projectBadgeName: { fontSize: 16, color: '#1B5E20', fontWeight: '700' },
  row: { flexDirection: 'row', gap: 12, paddingHorizontal: 16 },
  fieldFlex: { flex: 1 },
  field: { paddingHorizontal: 16, marginTop: 12 },
  label: {
    fontSize: 13, color: '#616161', fontWeight: '600',
    marginBottom: 6, textTransform: 'uppercase', letterSpacing: 0.5,
  },
  input: {
    backgroundColor: '#FFFFFF', borderRadius: 10, paddingHorizontal: 14,
    paddingVertical: 11, fontSize: 15, color: '#212121',
    borderWidth: 1, borderColor: '#E0E0E0',
  },
  helpText: { marginTop: 6, fontSize: 12, color: '#757575' },
  textArea: { minHeight: 80, textAlignVertical: 'top' },
  dropdown: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between',
    backgroundColor: '#FFFFFF', borderRadius: 10, paddingHorizontal: 14,
    paddingVertical: 11, borderWidth: 1, borderColor: '#E0E0E0',
  },
  dropdownOpen: { borderColor: '#2E7D32' },
  dropdownText: { fontSize: 15, color: '#212121' },
  dropdownPlaceholder: { color: '#BDBDBD' },
  dropdownChevron: { fontSize: 12, color: '#9E9E9E' },
  modalOverlay: {
    flex: 1, backgroundColor: 'rgba(0,0,0,0.4)',
    justifyContent: 'flex-end',
  },
  modalSheet: {
    backgroundColor: '#FFFFFF',
    borderTopLeftRadius: 20, borderTopRightRadius: 20,
    paddingBottom: 32, maxHeight: '60%',
  },
  modalHandle: {
    alignSelf: 'center', width: 40, height: 4,
    backgroundColor: '#E0E0E0', borderRadius: 2,
    marginTop: 12, marginBottom: 4,
  },
  modalTitle: {
    fontSize: 17, fontWeight: '700', color: '#212121',
    textAlign: 'center', paddingVertical: 14, borderBottomWidth: 1,
    borderBottomColor: '#F0F0F0',
  },
  optionList: { paddingVertical: 8 },
  separator: { height: 1, backgroundColor: '#F5F5F5' },
  option: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between',
    paddingHorizontal: 20, paddingVertical: 15,
  },
  optionSelected: { backgroundColor: '#E8F5E9' },
  optionText: { fontSize: 16, color: '#424242' },
  optionTextSelected: { color: '#2E7D32', fontWeight: '600' },
  checkmark: { fontSize: 16, color: '#2E7D32', fontWeight: '700' },
  emptyText: { textAlign: 'center', color: '#9E9E9E', paddingVertical: 20 },
  submitBtn: {
    backgroundColor: '#2E7D32', marginHorizontal: 16, marginTop: 24,
    paddingVertical: 15, borderRadius: 12, alignItems: 'center',
  },
  submitBtnText: { color: '#FFFFFF', fontSize: 16, fontWeight: '700' },
  bottomPad: { height: 40 },
});
