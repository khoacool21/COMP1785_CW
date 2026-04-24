package com.example.comp1786_main;

/**
 * Immutable model class for an Expense record.
 * Mirrors the expenses table in both SQLite and Supabase.
 */
public class Expense {

    private final long id;
    private final long projectId;
    private final String expenseCode;
    private final String date;        // DD/MM/YYYY
    private final double amount;
    private final String currency;    // GBP | USD | EUR | AUD | CAD
    private final String type;
    private final String paymentMethod;
    private final String claimant;
    private final String paymentStatus;
    private final String description; // nullable
    private final String location;    // nullable

    public Expense(
            long id, long projectId, String expenseCode, String date, double amount,
            String currency, String type, String paymentMethod,
            String claimant, String paymentStatus,
            String description, String location) {
        this.id = id;
        this.projectId = projectId;
        this.expenseCode = normalizeExpenseCode(expenseCode);
        this.date = date;
        this.amount = amount;
        this.currency = currency;
        this.type = type;
        this.paymentMethod = paymentMethod;
        this.claimant = claimant;
        this.paymentStatus = paymentStatus;
        this.description = description;
        this.location = location;
    }

    /** Build from a String[] row returned by DatabaseHelper.getExpensesForProject() / getExpenseById(). */
    public static Expense fromDbRow(String[] row) {
        return new Expense(
                parseLong(row[DatabaseHelper.IDX_EXP_ID]),
                parseLong(row[DatabaseHelper.IDX_EXP_PROJ]),
                row[DatabaseHelper.IDX_EXP_CODE],
                row[DatabaseHelper.IDX_EXP_DATE],
                parseDouble(row[DatabaseHelper.IDX_EXP_AMOUNT]),
                row[DatabaseHelper.IDX_EXP_CURR],
                row[DatabaseHelper.IDX_EXP_TYPE],
                row[DatabaseHelper.IDX_EXP_PAYM],
                row[DatabaseHelper.IDX_EXP_CLAIM],
                row[DatabaseHelper.IDX_EXP_STATUS],
                row[DatabaseHelper.IDX_EXP_DESC],
                row[DatabaseHelper.IDX_EXP_LOC]
        );
    }

    /** Build from a Supabase JSON row (Map). */
    public static Expense fromSupabaseRow(java.util.Map<String, Object> row) {
        return new Expense(
                row.get("id") != null ? ((Number) row.get("id")).longValue() : 0,
                row.get("project_id") != null ? ((Number) row.get("project_id")).longValue() : 0,
                row.get("expense_code") != null ? String.valueOf(row.get("expense_code")) : "",
                row.get("expense_date") != null ? String.valueOf(row.get("expense_date")) : "",
                row.get("amount") != null ? ((Number) row.get("amount")).doubleValue() : 0,
                row.get("currency") != null ? String.valueOf(row.get("currency")) : "",
                row.get("expense_type") != null ? String.valueOf(row.get("expense_type")) : "",
                row.get("payment_method") != null ? String.valueOf(row.get("payment_method")) : "",
                row.get("claimant") != null ? String.valueOf(row.get("claimant")) : "",
                row.get("payment_status") != null ? String.valueOf(row.get("payment_status")) : "",
                row.get("description") != null ? String.valueOf(row.get("description")) : "",
                row.get("location") != null ? String.valueOf(row.get("location")) : ""
        );
    }

    public long getId() { return id; }
    public long getProjectId() { return projectId; }
    public String getExpenseCode() { return expenseCode; }
    public String getDate() { return date; }
    public double getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getType() { return type; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getClaimant() { return claimant; }
    public String getPaymentStatus() { return paymentStatus; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }

    public String getFormattedAmount() {
        String symbol;
        switch (currency) {
            case "USD": symbol = "$"; break;
            case "EUR": symbol = "\u20AC"; break;
            case "AUD": symbol = "A$"; break;
            case "CAD": symbol = "C$"; break;
            default: symbol = "\u00A3"; break;
        }
        return symbol + String.format("%.2f", amount);
    }

    /** Convert to a JSON-compatible map for Supabase POST/PATCH. */
    public java.util.Map<String, Object> toMap() {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("project_id", projectId);
        map.put("expense_code", expenseCode);
        map.put("expense_date", date);
        map.put("amount", amount);
        map.put("currency", currency);
        map.put("expense_type", type);
        map.put("payment_method", paymentMethod);
        map.put("claimant", claimant);
        map.put("payment_status", paymentStatus);
        map.put("description", description);
        map.put("location", location);
        return map;
    }

    public static final String[] CURRENCIES = { "GBP", "USD", "EUR", "AUD", "CAD" };

    public static final String[] EXPENSE_TYPES = {
            "Travel",
            "Equipment",
            "Materials",
            "Services",
            "Software/Licenses",
            "Labour costs",
            "Utilities",
            "Miscellaneous"
    };

    public static final String[] PAYMENT_METHODS = {
            "Cash",
            "Credit Card",
            "Bank Transfer",
            "Cheque"
    };

    public static final String[] PAYMENT_STATUSES = {
            "Paid",
            "Pending",
            "Reimbursed"
    };

    public static String normalizeExpenseCode(String expenseCode) {
        return expenseCode == null ? "" : expenseCode.trim();
    }

    public static int currencyIndex(String currency) {
        return indexOfValue(CURRENCIES, currency);
    }

    public static int indexOfValue(String[] values, String value) {
        if (values == null || values.length == 0) {
            return 0;
        }
        if (value == null) {
            return 0;
        }
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return 0;
    }

    public static String[] typeOptionsFor(String currentValue) {
        return withLegacyOption(EXPENSE_TYPES, currentValue);
    }

    public static String[] paymentMethodOptionsFor(String currentValue) {
        return withLegacyOption(PAYMENT_METHODS, currentValue);
    }

    public static String[] statusOptionsFor(String currentValue) {
        return withLegacyOption(PAYMENT_STATUSES, currentValue);
    }

    private static String[] withLegacyOption(String[] canonicalValues, String currentValue) {
        String trimmed = currentValue == null ? "" : currentValue.trim();
        if (trimmed.isEmpty()) {
            return canonicalValues;
        }
        for (String canonicalValue : canonicalValues) {
            if (canonicalValue.equals(trimmed)) {
                return canonicalValues;
            }
        }
        String[] values = new String[canonicalValues.length + 1];
        values[0] = trimmed;
        System.arraycopy(canonicalValues, 0, values, 1, canonicalValues.length);
        return values;
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static double parseDouble(String value) {
        try {
            return Double.parseDouble(value);
        } catch (Exception ignored) {
            return 0.0;
        }
    }
}
