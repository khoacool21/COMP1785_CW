package com.example.comp1786_main;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DatabaseHelper extends SQLiteOpenHelper {

    // ── Schema ────────────────────────────────────────────────────────────
    private static final String DB_NAME    = "expense_tracker.db";
    // Keep the schema version at 11 so existing installs from earlier admin-app builds
    // do not crash with "Can't downgrade database from version 11 to 10" on startup.
    // Current schema changes still stop at v10; v11 is a compatibility version only.
    private static final int    DB_VERSION = 11;

    public static final String TABLE_PROJECTS = "projects";
    public static final String TABLE_EXPENSES = "expenses";

    // ── Projects columns ─────────────────────────────────────────────────
    public static final String COL_ID           = "id";
    public static final String COL_PROJECT_CODE = "project_code";
    public static final String COL_NAME         = "project_name";
    public static final String COL_DESCRIPTION  = "description";
    public static final String COL_START_DATE   = "start_date";
    public static final String COL_END_DATE     = "end_date";
    public static final String COL_MANAGER      = "manager";
    public static final String COL_STATUS       = "status";
    public static final String COL_BUDGET       = "budget";
    public static final String COL_SPECIAL      = "special_req";
    public static final String COL_CLIENT       = "client_info";
    public static final String COL_SYNC_STATUS  = "sync_status"; // "pending" | "synced" | "failed"
    public static final String COL_CLOUD_ID     = "cloud_id";     // Supabase row id

    // ── Expenses columns ─────────────────────────────────────────────────
    public static final String COL_EXP_ID              = "id";
    public static final String COL_EXP_CLOUD_PROJECT_ID = "cloud_project_id"; // Supabase project id (long)
    public static final String COL_EXP_PROJECT_ID       = "project_id";       // local SQLite project rowid
    public static final String COL_EXP_CODE             = "expense_code";     // coursework business id
    public static final String COL_EXP_DATE             = "expense_date";
    public static final String COL_EXP_AMOUNT           = "amount";
    public static final String COL_EXP_CURRENCY         = "currency";
    public static final String COL_EXP_TYPE             = "expense_type";
    public static final String COL_EXP_PAYMENT_METH     = "payment_method";
    public static final String COL_EXP_CLAIMANT         = "claimant";
    public static final String COL_EXP_STATUS           = "payment_status";
    public static final String COL_EXP_DESC             = "description";
    public static final String COL_EXP_LOCATION         = "location";
    public static final String COL_EXP_SYNC_STATUS      = "sync_status"; // "pending" | "synced" | "failed"

    // Sync status constants
    public static final String SYNC_PENDING = "pending";
    public static final String SYNC_SYNCED  = "synced";
    public static final String SYNC_FAILED  = "failed";

    private static final String CREATE_EXPENSE_CODE_INDEX =
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_expenses_expense_code_unique ON "
                    + TABLE_EXPENSES + "(" + COL_EXP_CODE + " COLLATE NOCASE) "
                    + "WHERE " + COL_EXP_CODE + " IS NOT NULL AND TRIM(" + COL_EXP_CODE + ") <> ''";

    // ── DDL ───────────────────────────────────────────────────────────────
    private static final String CREATE_PROJECTS =
            "CREATE TABLE " + TABLE_PROJECTS + " ("
                    + COL_ID           + " INTEGER PRIMARY KEY, "
                    + COL_PROJECT_CODE + " TEXT NOT NULL, "
                    + COL_NAME         + " TEXT NOT NULL, "
                    + COL_DESCRIPTION  + " TEXT NOT NULL, "
                    + COL_START_DATE   + " TEXT NOT NULL, "
                    + COL_END_DATE     + " TEXT NOT NULL, "
                    + COL_MANAGER      + " TEXT NOT NULL, "
                    + COL_STATUS       + " TEXT NOT NULL, "
                    + COL_BUDGET       + " REAL NOT NULL, "
                    + COL_SPECIAL      + " TEXT, "
                    + COL_CLIENT       + " TEXT, "
                    + COL_SYNC_STATUS  + " TEXT NOT NULL DEFAULT 'pending', "
                    + COL_CLOUD_ID     + " INTEGER)";

    private static final String CREATE_EXPENSES =
            "CREATE TABLE " + TABLE_EXPENSES + " ("
                    + COL_EXP_ID               + " INTEGER PRIMARY KEY, "
                    + COL_EXP_CLOUD_PROJECT_ID + " INTEGER, "
                    + COL_EXP_PROJECT_ID       + " INTEGER, "
                    + COL_EXP_CODE             + " TEXT, "
                    + COL_EXP_DATE             + " TEXT NOT NULL, "
                    + COL_EXP_AMOUNT           + " REAL NOT NULL, "
                    + COL_EXP_CURRENCY         + " TEXT NOT NULL, "
                    + COL_EXP_TYPE             + " TEXT NOT NULL, "
                    + COL_EXP_PAYMENT_METH     + " TEXT NOT NULL, "
                    + COL_EXP_CLAIMANT         + " TEXT NOT NULL, "
                    + COL_EXP_STATUS           + " TEXT NOT NULL, "
                    + COL_EXP_DESC             + " TEXT, "
                    + COL_EXP_LOCATION         + " TEXT, "
                    + COL_EXP_SYNC_STATUS      + " TEXT NOT NULL DEFAULT 'pending', "
                    + "FOREIGN KEY(" + COL_EXP_PROJECT_ID + ") REFERENCES "
                    + TABLE_PROJECTS + "(" + COL_ID + ") ON DELETE CASCADE)";

    // ── Constructor ──────────────────────────────────────────────────────
    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_PROJECTS);
        db.execSQL(CREATE_EXPENSES);
        db.execSQL(CREATE_EXPENSE_CODE_INDEX);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        // Migrate from v2 to v3: add sync_status columns without dropping data
        if (oldV < 3) {
            db.execSQL("ALTER TABLE " + TABLE_PROJECTS
                    + " ADD COLUMN " + COL_SYNC_STATUS
                    + " TEXT NOT NULL DEFAULT 'pending'");
            db.execSQL("ALTER TABLE " + TABLE_EXPENSES
                    + " ADD COLUMN " + COL_EXP_SYNC_STATUS
                    + " TEXT NOT NULL DEFAULT 'pending'");
        }
        // Migrate from v3 to v4: add cloud_project_id column to expenses
        if (oldV < 4) {
            db.execSQL("ALTER TABLE " + TABLE_EXPENSES
                    + " ADD COLUMN " + COL_EXP_CLOUD_PROJECT_ID
                    + " INTEGER");
        }
        // Migrate from v4 to v5: add cloud_id column to projects
        if (oldV < 5) {
            db.execSQL("ALTER TABLE " + TABLE_PROJECTS
                    + " ADD COLUMN " + COL_CLOUD_ID
                    + " INTEGER");
        }
        // Migrate from v5/v6 to v7: make project_id nullable in expenses.
        // SQLite does not support DROP COLUMN on a column that is part of a foreign
        // key constraint, so we do a full table rebuild (rename → create new → copy → drop).
        if (oldV < 7) {
            migrateProjectIdNullable(db);
        }
        // Migrate v7→v8: add cloud_expense_id column  [DEPRECATED — removed in v9]
        if (oldV < 8) {
            // cloud_expense_id is now deprecated; migration to v8 is a no-op.
            // Existing v8 users with cloud_expense_id data will be cleaned up in v9.
        }
        // Migrate v8→v9: drop cloud_expense_id column (SQLite cannot DROP COLUMN — rebuild)
        if (oldV < 9) {
            migrateDropCloudExpenseId(db);
        }
        if (oldV < 10) {
            db.execSQL("ALTER TABLE " + TABLE_EXPENSES
                    + " ADD COLUMN " + COL_EXP_CODE + " TEXT");
        }
        db.execSQL(CREATE_EXPENSE_CODE_INDEX);
    }

    /**
     * Full table rebuild to make project_id nullable in the expenses table.
     * SQLite cannot ALTER TABLE DROP COLUMN when the column participates in a FK.
     */
    private void migrateProjectIdNullable(SQLiteDatabase db) {
        String tmp = TABLE_EXPENSES + "_tmp";
        String sqlNew = "CREATE TABLE " + tmp + " ("
                + COL_EXP_ID              + " INTEGER PRIMARY KEY, "
                + COL_EXP_CLOUD_PROJECT_ID + " INTEGER, "
                + COL_EXP_PROJECT_ID       + " INTEGER, "        // ← nullable now
                + COL_EXP_DATE             + " TEXT NOT NULL, "
                + COL_EXP_AMOUNT           + " REAL NOT NULL, "
                + COL_EXP_CURRENCY         + " TEXT NOT NULL, "
                + COL_EXP_TYPE             + " TEXT NOT NULL, "
                + COL_EXP_PAYMENT_METH     + " TEXT NOT NULL, "
                + COL_EXP_CLAIMANT         + " TEXT NOT NULL, "
                + COL_EXP_STATUS           + " TEXT NOT NULL, "
                + COL_EXP_DESC             + " TEXT, "
                + COL_EXP_LOCATION         + " TEXT, "
                + COL_EXP_SYNC_STATUS      + " TEXT NOT NULL DEFAULT 'pending', "
                + "FOREIGN KEY(" + COL_EXP_PROJECT_ID + ") REFERENCES "
                + TABLE_PROJECTS + "(" + COL_ID + ") ON DELETE CASCADE)";

        String copy = "INSERT INTO " + tmp + " SELECT "
                + COL_EXP_ID + ", "
                + COL_EXP_CLOUD_PROJECT_ID + ", "
                + COL_EXP_PROJECT_ID + ", "
                + COL_EXP_DATE + ", "
                + COL_EXP_AMOUNT + ", "
                + COL_EXP_CURRENCY + ", "
                + COL_EXP_TYPE + ", "
                + COL_EXP_PAYMENT_METH + ", "
                + COL_EXP_CLAIMANT + ", "
                + COL_EXP_STATUS + ", "
                + COL_EXP_DESC + ", "
                + COL_EXP_LOCATION + ", "
                + COL_EXP_SYNC_STATUS
                + " FROM " + TABLE_EXPENSES;

        String dropOld  = "DROP TABLE " + TABLE_EXPENSES;
        String rename   = "ALTER TABLE " + tmp + " RENAME TO " + TABLE_EXPENSES;

        db.execSQL(sqlNew);
        db.execSQL(copy);
        db.execSQL(dropOld);
        db.execSQL(rename);
    }

    /**
     * Full table rebuild to drop the cloud_expense_id column from expenses.
     * SQLite cannot ALTER TABLE DROP COLUMN, so we rebuild the table.
     */
    private void migrateDropCloudExpenseId(SQLiteDatabase db) {
        String tmp = TABLE_EXPENSES + "_tmp";
        String sqlNew = "CREATE TABLE " + tmp + " ("
                + COL_EXP_ID               + " INTEGER PRIMARY KEY, "
                + COL_EXP_CLOUD_PROJECT_ID + " INTEGER, "
                + COL_EXP_PROJECT_ID       + " INTEGER, "
                + COL_EXP_DATE             + " TEXT NOT NULL, "
                + COL_EXP_AMOUNT           + " REAL NOT NULL, "
                + COL_EXP_CURRENCY         + " TEXT NOT NULL, "
                + COL_EXP_TYPE             + " TEXT NOT NULL, "
                + COL_EXP_PAYMENT_METH     + " TEXT NOT NULL, "
                + COL_EXP_CLAIMANT         + " TEXT NOT NULL, "
                + COL_EXP_STATUS           + " TEXT NOT NULL, "
                + COL_EXP_DESC             + " TEXT, "
                + COL_EXP_LOCATION         + " TEXT, "
                + COL_EXP_SYNC_STATUS      + " TEXT NOT NULL DEFAULT 'pending', "
                + "FOREIGN KEY(" + COL_EXP_PROJECT_ID + ") REFERENCES "
                + TABLE_PROJECTS + "(" + COL_ID + ") ON DELETE CASCADE)";

        // Copy all columns except cloud_expense_id (was at index 1 in v8)
        String copy = "INSERT INTO " + tmp + " SELECT "
                + COL_EXP_ID + ", "
                + COL_EXP_CLOUD_PROJECT_ID + ", "
                + COL_EXP_PROJECT_ID + ", "
                + COL_EXP_DATE + ", "
                + COL_EXP_AMOUNT + ", "
                + COL_EXP_CURRENCY + ", "
                + COL_EXP_TYPE + ", "
                + COL_EXP_PAYMENT_METH + ", "
                + COL_EXP_CLAIMANT + ", "
                + COL_EXP_STATUS + ", "
                + COL_EXP_DESC + ", "
                + COL_EXP_LOCATION + ", "
                + COL_EXP_SYNC_STATUS
                + " FROM " + TABLE_EXPENSES;

        String dropOld  = "DROP TABLE " + TABLE_EXPENSES;
        String rename   = "ALTER TABLE " + tmp + " RENAME TO " + TABLE_EXPENSES;

        db.execSQL(sqlNew);
        db.execSQL(copy);
        db.execSQL(dropOld);
        db.execSQL(rename);
        Log.i("DatabaseHelper", "migrateDropCloudExpenseId: rebuilt expenses table — cloud_expense_id removed");
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    // ════════════════════════════════════════════════════════════════════
    // PROJECTS  CRUD
    // ════════════════════════════════════════════════════════════════════

    // Index constants for String[] returned by getAllProjects():
    //   [0]=id, [1]=code, [2]=name, [3]=desc, [4]=start, [5]=end,
    //   [6]=manager, [7]=status, [8]=budget, [9]=special, [10]=client, [11]=sync_status
    public static final int IDX_ID     = 0;
    public static final int IDX_CODE   = 1;
    public static final int IDX_NAME   = 2;
    public static final int IDX_DESC   = 3;
    public static final int IDX_START  = 4;
    public static final int IDX_END    = 5;
    public static final int IDX_MGR    = 6;
    public static final int IDX_STATUS = 7;
    public static final int IDX_BUDGET = 8;
    public static final int IDX_SPEC   = 9;
    public static final int IDX_CLIENT = 10;
    public static final int IDX_SYNC   = 11;

    public long insertProject(
            String code, String name, String desc,
            String start, String end, String manager,
            String status, double budget,
            String special, String client) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        // Use negative IDs for locally-created projects so they never collide
        // with Supabase cloud IDs (which are always positive)
        long localId = -(System.currentTimeMillis() % 1_000_000_000L);
        cv.put(COL_ID,            localId);
        cv.put(COL_PROJECT_CODE, code);
        cv.put(COL_NAME,         name);
        cv.put(COL_DESCRIPTION,  desc);
        cv.put(COL_START_DATE,   start);
        cv.put(COL_END_DATE,     end);
        cv.put(COL_MANAGER,      manager);
        cv.put(COL_STATUS,       status);
        cv.put(COL_BUDGET,       budget);
        cv.put(COL_SPECIAL,      special);
        cv.put(COL_CLIENT,       client);
        cv.put(COL_SYNC_STATUS,  SYNC_PENDING);   // always start as pending
        db.insert(TABLE_PROJECTS, null, cv);
        return localId;
    }

    /**
     * Returns the Supabase cloud project id for a local project, or -1 if not found.
     * Uses project_code as the matching key (both local and cloud rows share this field).
     */
    public long getCloudProjectIdByCode(String projectCode) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_ID + " FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_PROJECT_CODE + " = ?",
                new String[]{ projectCode });
        long id = -1;
        if (cursor.moveToFirst()) id = cursor.getLong(0);
        cursor.close();
        return id;
    }

    public List<String[]> getAllProjects() {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_PROJECTS + " ORDER BY id DESC", null);
        if (cursor.moveToFirst()) {
            do {
                list.add(new String[]{
                        String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_PROJECT_CODE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_START_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_END_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_MANAGER)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS)),
                        String.valueOf(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_BUDGET))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SPECIAL)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_CLIENT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SYNC_STATUS))
                });
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    // ════════════════════════════════════════════════════════════════════════
    // SEARCH & FILTER METHODS
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Basic text search — matches project_code, project_name, description,
     * manager, or client_info (case-insensitive, partial match).
     */
    public List<String[]> searchProjects(String query) {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String q = "%" + query.trim() + "%";
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_PROJECTS +
                        " WHERE LOWER(" + COL_PROJECT_CODE + ") LIKE LOWER(?)" +
                        "    OR LOWER(" + COL_NAME        + ") LIKE LOWER(?)" +
                        "    OR LOWER(" + COL_DESCRIPTION + ") LIKE LOWER(?)" +
                        "    OR LOWER(" + COL_MANAGER     + ") LIKE LOWER(?)" +
                        "    OR LOWER(" + COL_CLIENT      + ") LIKE LOWER(?)" +
                        " ORDER BY id DESC",
                new String[]{ q, q, q, q, q });
        if (cursor.moveToFirst()) {
            do {
                list.add(new String[]{
                        String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_PROJECT_CODE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_START_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_END_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_MANAGER)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS)),
                        String.valueOf(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_BUDGET))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SPECIAL)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_CLIENT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SYNC_STATUS))
                });
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    /**
     * Full advanced search — combines optional status, manager, date-from,
     * and date-to filters with the optional basic-text query.
     * All parameters are optional (pass null/empty to skip that filter).
     * Dates are stored as DD/MM/YYYY strings, so range filters must compare
     * normalized YYYYMMDD keys instead of raw text.
     */
    public List<String[]> advancedSearchProjects(
            String textQuery,
            String status,
            String manager,
            String dateFrom,
            String dateTo) {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();

        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_PROJECTS + " WHERE 1=1");
        java.util.ArrayList<String> args = new java.util.ArrayList<>();

        if (textQuery != null && !textQuery.trim().isEmpty()) {
            String q = "%" + textQuery.trim() + "%";
            sql.append(" AND (LOWER(").append(COL_PROJECT_CODE).append(") LIKE LOWER(?)")
               .append("    OR LOWER(").append(COL_NAME).append(") LIKE LOWER(?)")
               .append("    OR LOWER(").append(COL_DESCRIPTION).append(") LIKE LOWER(?)")
               .append("    OR LOWER(").append(COL_MANAGER).append(") LIKE LOWER(?)")
               .append("    OR LOWER(").append(COL_CLIENT).append(") LIKE LOWER(?))");
            args.add(q); args.add(q); args.add(q); args.add(q); args.add(q);
        }

        if (status != null && !status.isEmpty()) {
            sql.append(" AND ").append(COL_STATUS).append(" = ?");
            args.add(status);
        }

        if (manager != null && !manager.trim().isEmpty()) {
            sql.append(" AND LOWER(").append(COL_MANAGER).append(") LIKE LOWER(?)");
            args.add("%" + manager.trim() + "%");
        }

        String normalizedDateFrom = toSortableDateKey(dateFrom);
        if (normalizedDateFrom != null) {
            sql.append(" AND ").append(sortableDateExpr(COL_START_DATE)).append(" >= ?");
            args.add(normalizedDateFrom);
        }

        String normalizedDateTo = toSortableDateKey(dateTo);
        if (normalizedDateTo != null) {
            sql.append(" AND ").append(sortableDateExpr(COL_END_DATE)).append(" <= ?");
            args.add(normalizedDateTo);
        }

        sql.append(" ORDER BY id DESC");

        Cursor cursor = db.rawQuery(sql.toString(), args.toArray(new String[0]));
        if (cursor.moveToFirst()) {
            do {
                list.add(new String[]{
                        String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_PROJECT_CODE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_START_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_END_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_MANAGER)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS)),
                        String.valueOf(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_BUDGET))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SPECIAL)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_CLIENT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SYNC_STATUS))
                });
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    private static String sortableDateExpr(String column) {
        return "substr(" + column + ", 7, 4) || substr(" + column + ", 4, 2) || substr(" + column + ", 1, 2)";
    }

    private static String toSortableDateKey(String date) {
        if (date == null) {
            return null;
        }

        String trimmed = date.trim();
        if (!trimmed.matches("\\d{2}/\\d{2}/\\d{4}")) {
            return null;
        }

        return trimmed.substring(6, 10) + trimmed.substring(3, 5) + trimmed.substring(0, 2);
    }

    /** Returns only projects that have NOT been synced yet */
    public List<String[]> getUnsyncedProjects() {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_SYNC_STATUS + " = ?",
                new String[]{ SYNC_PENDING });
        if (cursor.moveToFirst()) {
            do {
                list.add(new String[]{
                        String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_PROJECT_CODE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_START_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_END_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_MANAGER)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS)),
                        String.valueOf(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_BUDGET))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SPECIAL)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_CLIENT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SYNC_STATUS))
                });
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    public int updateProject(
            long id, String code, String name, String desc,
            String start, String end, String manager,
            String status, double budget,
            String special, String client) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_PROJECT_CODE, code); cv.put(COL_NAME, name);
        cv.put(COL_DESCRIPTION, desc);   cv.put(COL_START_DATE, start);
        cv.put(COL_END_DATE, end);       cv.put(COL_MANAGER, manager);
        cv.put(COL_STATUS, status);      cv.put(COL_BUDGET, budget);
        cv.put(COL_SPECIAL, special);    cv.put(COL_CLIENT, client);
        cv.put(COL_SYNC_STATUS, SYNC_PENDING); // mark dirty on update
        int rows = db.update(TABLE_PROJECTS, cv, COL_ID + "=?",
                new String[]{ String.valueOf(id) });
        return rows;
    }

    public void deleteProject(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_PROJECTS, COL_ID + "=?",
                new String[]{ String.valueOf(id) });
    }

    public void resetDatabase() {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM " + TABLE_EXPENSES);
        db.execSQL("DELETE FROM " + TABLE_PROJECTS);
    }

    // Mark a project as synced
    public void markProjectSynced(long id) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SYNC_STATUS, SYNC_SYNCED);
        db.update(TABLE_PROJECTS, cv, COL_ID + "=?",
                new String[]{ String.valueOf(id) });
    }

    public void markProjectSyncFailed(long id) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_SYNC_STATUS, SYNC_FAILED);
        db.update(TABLE_PROJECTS, cv, COL_ID + "=?",
                new String[]{ String.valueOf(id) });
    }

    // Count unsynced projects
    public int getUnsyncedProjectCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_SYNC_STATUS + " = ?",
                new String[]{ SYNC_PENDING });
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    public int getSyncedProjectCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_SYNC_STATUS + " = ?",
                new String[]{ SYNC_SYNCED });
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    // ════════════════════════════════════════════════════════════════════
    // EXPENSES  CRUD
    // ════════════════════════════════════════════════════════════════════

    // Index constants for String[] returned by getExpensesForProject():
    //   [0]=id, [1]=cloud_project_id, [2]=project_id, [3]=date, [4]=amount,
    //   [5]=currency, [6]=type, [7]=payment_method, [8]=claimant,
    //   [9]=payment_status, [10]=description, [11]=location, [12]=expense_code,
    //   [13]=sync_status
    public static final int IDX_EXP_ID         = 0;
    public static final int IDX_EXP_CLOUD_PROJ = 1; // cloud Supabase project id
    public static final int IDX_EXP_PROJ       = 2;
    public static final int IDX_EXP_DATE       = 3;
    public static final int IDX_EXP_AMOUNT     = 4;
    public static final int IDX_EXP_CURR       = 5;
    public static final int IDX_EXP_TYPE       = 6;
    public static final int IDX_EXP_PAYM       = 7;
    public static final int IDX_EXP_CLAIM      = 8;
    public static final int IDX_EXP_STATUS     = 9;
    public static final int IDX_EXP_DESC       = 10;
    public static final int IDX_EXP_LOC        = 11;
    public static final int IDX_EXP_CODE       = 12;
    public static final int IDX_EXP_SYNC       = 13;

    public long insertExpense(
            long projectId, String expenseCode, String date, double amount,
            String currency, String type, String paymentMethod,
            String claimant, String status,
            String description, String location) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        // Use negative IDs for locally-created expenses so they never collide
        // with cloud IDs (which are always positive)
        long localId = -(System.currentTimeMillis() % 1_000_000_000L);
        cv.put(COL_EXP_ID, localId);
        // Negative IDs are valid local row ids for unsynced projects.
        if (projectId != -1 && projectId != 0) {
            cv.put(COL_EXP_PROJECT_ID, projectId);
        }
        cv.put(COL_EXP_CODE, Expense.normalizeExpenseCode(expenseCode));
        cv.put(COL_EXP_DATE, date);
        cv.put(COL_EXP_AMOUNT, amount);
        cv.put(COL_EXP_CURRENCY, currency);
        cv.put(COL_EXP_TYPE, type);
        cv.put(COL_EXP_PAYMENT_METH, paymentMethod);
        cv.put(COL_EXP_CLAIMANT, claimant);
        cv.put(COL_EXP_STATUS, status);
        cv.put(COL_EXP_DESC, description);
        cv.put(COL_EXP_LOCATION, location);
        cv.put(COL_EXP_SYNC_STATUS, SYNC_PENDING);  // always start as pending

        // Resolve the project's cloud_id and store it on the expense.
        // This makes new expenses immediately syncable without needing a sync-fix pass.
        long cloudProjectId = resolveProjectCloudId(projectId);
        if (cloudProjectId > 0) {
            cv.put(COL_EXP_CLOUD_PROJECT_ID, cloudProjectId);
        }
        // If cloudProjectId is -1 (project not yet synced), cloud_project_id is left null
        // and will be resolved at sync time from the project's cloud_id.

        Log.d("DatabaseHelper", "insertExpense: ATTEMPTING INSERT"
                + "  localId=" + localId
                + "  projectId=" + projectId
                + "  expenseCode=" + Expense.normalizeExpenseCode(expenseCode)
                + "  cloudProjectId=" + (cloudProjectId > 0 ? cloudProjectId : "null")
                + "  sync_status='" + SYNC_PENDING + "'"
                + "  amount=" + amount + "  type=" + type);

        long insertResult = db.insert(TABLE_EXPENSES, null, cv);

        if (insertResult == -1) {
            // INSERT FAILED — the most common cause is that project_id was missing
            // or stale, meaning the parent project doesn't exist in local SQLite yet.
            // This can happen when ExpenseListActivity / AddExpenseActivity receives a stale
            // project ID after the user has reset or re-synced the database.
            Log.e("DatabaseHelper", "insertExpense: *** INSERT FAILED *** returned -1."
                    + "  projectId=" + projectId
                    + "  cloudProjectId=" + (cloudProjectId > 0 ? cloudProjectId : "null")
                    + "  cloud_project_id column will be null → this expense cannot sync."
                    + "  Fix: ensure the Activity resolves the current local project id via"
                    + "  getProjectIdByCode(projectCode) before calling insertExpense.");
            return -1;
        }

        // VERIFY: immediately read back the row to confirm it was actually inserted
        Cursor verify = db.rawQuery(
                "SELECT " + COL_EXP_SYNC_STATUS + " FROM " + TABLE_EXPENSES
                        + " WHERE " + COL_EXP_ID + " = ?",
                new String[]{ String.valueOf(localId) });
        String actualStatus = "NOT FOUND";
        if (verify.moveToFirst()) {
            actualStatus = verify.getString(0);
        }
        verify.close();
        Log.d("DatabaseHelper", "insertExpense: SUCCESS expense id=" + localId
                + "  local project_id=" + projectId
                + "  expense_code=" + Expense.normalizeExpenseCode(expenseCode)
                + "  cloud_project_id=" + (cloudProjectId > 0 ? cloudProjectId : "null")
                + "  db.sync_status='" + actualStatus + "'"
                + "  (expected: '" + SYNC_PENDING + "')");
        return localId;
    }

    /**
     * Looks up the cloud_id of a local project. Returns -1 if the project has not
     * been synced to Supabase yet (cloud_id is null).
     * Used when inserting expenses to pre-populate cloud_project_id.
     */
    private long resolveProjectCloudId(long projectId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_CLOUD_ID + " FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_ID + " = ?",
                new String[]{ String.valueOf(projectId) });
        long cloudId = -1;
        if (cursor.moveToFirst() && !cursor.isNull(0)) {
            cloudId = cursor.getLong(0);
        }
        cursor.close();
        return cloudId;
    }

    public List<String[]> getExpensesForProject(long projectId) {
        return getExpensesForProjectWhere(COL_EXP_PROJECT_ID + " = ?",
                new String[]{ String.valueOf(projectId) });
    }

    /**
     * Looks up the current (post-sync) local SQLite row id for a project by its
     * stable project_code.  Use this instead of holding a stale id across sync.
     */
    public long getProjectIdByCode(String projectCode) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_ID + " FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_PROJECT_CODE + " = ?",
                new String[]{ projectCode });
        long id = -1;
        if (cursor.moveToFirst()) id = cursor.getLong(0);
        cursor.close();
        return id;
    }

    /**
     * Returns the Supabase cloud id for a local project row.
     * Returns -1 if the project has not been pushed to Supabase yet (cloud_id is null).
     *
     * After `updateProjectCloudId()` migrates a project, the local row's `id`
     * and `cloud_id` columns BOTH equal the cloud id. This method detects that
     * case and returns the local `id` directly, avoiding a pointless second query.
     *
     * Used by SyncActivity when pushing expenses to resolve the correct project_id.
     */
    public long getProjectCloudId(long localProjectRowId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_ID + ", " + COL_CLOUD_ID + " FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_ID + " = ?",
                new String[]{ String.valueOf(localProjectRowId) });
        long cloudId = -1;
        if (cursor.moveToFirst()) {
            // If cloud_id is null but id > 0, the project was created from Supabase
            // (id == cloud id).  In that case the local id IS the cloud id.
            if (!cursor.isNull(1)) {
                cloudId = cursor.getLong(1);  // cloud_id column is populated
            } else if (cursor.getLong(0) > 0) {
                // cloud_id is null — project never pushed.  Return -1 so the
                // sync fails with a clear error rather than sending an invalid id.
                cloudId = -1;
            }
        }
        cursor.close();
        return cloudId;
    }

    /**
     * Queries expenses for a project by its stable project_code.
     * Use this from activities that hold a projectCode rather than a local row id.
     */
    public List<String[]> getExpensesForProjectByCode(String projectCode) {
        return getExpensesForProjectWhere(
                "project_id IN (SELECT " + COL_ID + " FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_PROJECT_CODE + " = ?)",
                new String[]{ projectCode });
    }

    private List<String[]> getExpensesForProjectWhere(String whereClause, String[] whereArgs) {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_EXPENSES
                        + " WHERE " + whereClause
                        + " ORDER BY " + COL_EXP_DATE + " DESC",
                whereArgs);
        if (cursor.moveToFirst()) {
            do {
                // Guard against null project_id (can occur if parent project was deleted
                // without cascade triggering, or if insert/update set it to null)
                int projectIdCol = cursor.getColumnIndexOrThrow(COL_EXP_PROJECT_ID);
                String projectIdStr = cursor.isNull(projectIdCol)
                        ? "" : String.valueOf(cursor.getLong(projectIdCol));
                int cloudProjCol = cursor.getColumnIndexOrThrow(COL_EXP_CLOUD_PROJECT_ID);
                String cloudProjStr = (!cursor.isNull(cloudProjCol))
                        ? String.valueOf(cursor.getLong(cloudProjCol)) : "";
                list.add(new String[]{
                        String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_EXP_ID))),
                        cloudProjStr,
                        projectIdStr,
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DATE)),
                        String.valueOf(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_EXP_AMOUNT))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CURRENCY)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_TYPE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_PAYMENT_METH)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CLAIMANT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_STATUS)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DESC)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_LOCATION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CODE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_SYNC_STATUS))
                });
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    public String[] getExpenseById(long expenseId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_EXPENSES + " WHERE " + COL_EXP_ID + " = ?",
                new String[]{ String.valueOf(expenseId) });
        String[] row = null;
        if (cursor.moveToFirst()) {
            int projectIdCol = cursor.getColumnIndexOrThrow(COL_EXP_PROJECT_ID);
            String projectIdStr = cursor.isNull(projectIdCol)
                    ? "" : String.valueOf(cursor.getLong(projectIdCol));
            int cloudProjCol = cursor.getColumnIndexOrThrow(COL_EXP_CLOUD_PROJECT_ID);
            String cloudProjStr = (!cursor.isNull(cloudProjCol))
                    ? String.valueOf(cursor.getLong(cloudProjCol)) : "";
            row = new String[]{
                    String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_EXP_ID))),
                    cloudProjStr,
                    projectIdStr,
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DATE)),
                    String.valueOf(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_EXP_AMOUNT))),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CURRENCY)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_TYPE)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_PAYMENT_METH)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CLAIMANT)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_STATUS)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DESC)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_LOCATION)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CODE)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_SYNC_STATUS))
            };
        }
        cursor.close();
        return row;
    }

    public int updateExpense(
            long id, long projectId, String expenseCode, String date, double amount,
            String currency, String type, String paymentMethod,
            String claimant, String status,
            String description, String location) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_EXP_PROJECT_ID, projectId);
        cv.put(COL_EXP_CODE, Expense.normalizeExpenseCode(expenseCode));
        cv.put(COL_EXP_DATE, date);
        cv.put(COL_EXP_AMOUNT, amount);
        cv.put(COL_EXP_CURRENCY, currency);
        cv.put(COL_EXP_TYPE, type);
        cv.put(COL_EXP_PAYMENT_METH, paymentMethod);
        cv.put(COL_EXP_CLAIMANT, claimant);
        cv.put(COL_EXP_STATUS, status);
        cv.put(COL_EXP_DESC, description);
        cv.put(COL_EXP_LOCATION, location);
        cv.put(COL_EXP_SYNC_STATUS, SYNC_PENDING);  // mark dirty on update
        int rows = db.update(TABLE_EXPENSES, cv, COL_EXP_ID + "=?",
                new String[]{ String.valueOf(id) });
        return rows;
    }

    public boolean expenseCodeExists(String expenseCode, long excludeExpenseId) {
        String normalizedExpenseCode = Expense.normalizeExpenseCode(expenseCode);
        if (normalizedExpenseCode.isEmpty()) {
            return false;
        }

        SQLiteDatabase db = getReadableDatabase();
        StringBuilder sql = new StringBuilder(
                "SELECT 1 FROM " + TABLE_EXPENSES
                        + " WHERE LOWER(" + COL_EXP_CODE + ") = LOWER(?)");
        java.util.ArrayList<String> args = new java.util.ArrayList<>();
        args.add(normalizedExpenseCode);

        if (excludeExpenseId != -1) {
            sql.append(" AND ").append(COL_EXP_ID).append(" <> ?");
            args.add(String.valueOf(excludeExpenseId));
        }

        Cursor cursor = db.rawQuery(sql.toString(), args.toArray(new String[0]));
        boolean exists = cursor.moveToFirst();
        cursor.close();
        return exists;
    }

    public void deleteExpense(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_EXPENSES, COL_EXP_ID + "=?",
                new String[]{ String.valueOf(id) });
    }

    public double getTotalExpensesForProject(long projectId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT SUM(" + COL_EXP_AMOUNT + ") FROM " + TABLE_EXPENSES
                        + " WHERE " + COL_EXP_PROJECT_ID + " = ?",
                new String[]{ String.valueOf(projectId) });
        double total = 0;
        if (cursor.moveToFirst()) total = cursor.getDouble(0);
        cursor.close();
        return total;
    }

    /** Returns ALL expenses that have NOT been synced yet */
    public List<String[]> getUnsyncedExpenses() {
        List<String[]> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Log.d("DatabaseHelper", "getUnsyncedExpenses: QUERY"
                + "  WHERE " + COL_EXP_SYNC_STATUS + " = '" + SYNC_PENDING + "'");
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_EXPENSES
                        + " WHERE " + COL_EXP_SYNC_STATUS + " = ?"
                        + " ORDER BY " + COL_EXP_ID + " ASC",
                new String[]{ SYNC_PENDING });

        Log.d("DatabaseHelper", "getUnsyncedExpenses: cursor count=" + cursor.getCount());

        if (cursor.moveToFirst()) {
            do {
                int cloudProjCol = cursor.getColumnIndexOrThrow(COL_EXP_CLOUD_PROJECT_ID);
                String cloudProjStr = (!cursor.isNull(cloudProjCol))
                        ? String.valueOf(cursor.getLong(cloudProjCol)) : "";
                list.add(new String[]{
                        String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_EXP_ID))),
                        cloudProjStr,
                        cursor.isNull(cursor.getColumnIndexOrThrow(COL_EXP_PROJECT_ID))
                                ? ""
                                : String.valueOf(cursor.getLong(cursor.getColumnIndexOrThrow(COL_EXP_PROJECT_ID))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DATE)),
                        String.valueOf(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_EXP_AMOUNT))),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CURRENCY)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_TYPE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_PAYMENT_METH)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CLAIMANT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_STATUS)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DESC)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_LOCATION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CODE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_SYNC_STATUS))
                });
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    public void markExpenseSynced(long id) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_EXP_SYNC_STATUS, SYNC_SYNCED);
        db.update(TABLE_EXPENSES, cv, COL_EXP_ID + "=?",
                new String[]{ String.valueOf(id) });
    }

    public void markExpenseSyncFailed(long id) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_EXP_SYNC_STATUS, SYNC_FAILED);
        db.update(TABLE_EXPENSES, cv, COL_EXP_ID + "=?",
                new String[]{ String.valueOf(id) });
    }

    /**
     * Replaces the local SQLite row with one keyed to its Supabase cloud expense id,
     * after a successful POST to Supabase. Mirrors updateProjectCloudId exactly.
     *
     * All work is inside ONE atomic transaction:
     *   1. Delete old row  (within transaction — cannot silently lose data on failure)
     *   2. Insert new row  (within same transaction — atomic)
     *
     * @param localId  The current local SQLite row id (negative)
     * @param cloudId  The Supabase cloud expense id returned from POST response
     */
    public void updateExpenseCloudId(long localId, long cloudId) {
        // Step 1: read the full row before touching anything
        SQLiteDatabase dbRead = getReadableDatabase();
        Cursor cursor = dbRead.rawQuery(
                "SELECT * FROM " + TABLE_EXPENSES + " WHERE " + COL_EXP_ID + " = ?",
                new String[]{ String.valueOf(localId) });
        ContentValues cv = null;
        if (cursor.moveToFirst()) {
            cv = new ContentValues();
            cv.put(COL_EXP_ID,               cloudId);
            // cloud_project_id: use the stored value if present, otherwise fall back
            // to the local project_id (which may have been updated to cloud id already)
            int cloudProjCol = cursor.getColumnIndexOrThrow(COL_EXP_CLOUD_PROJECT_ID);
            if (!cursor.isNull(cloudProjCol)) {
                cv.put(COL_EXP_CLOUD_PROJECT_ID, cursor.getLong(cloudProjCol));
            }
            cv.put(COL_EXP_PROJECT_ID,       cursor.getLong(cursor.getColumnIndexOrThrow(COL_EXP_PROJECT_ID)));
            cv.put(COL_EXP_CODE,             cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CODE)));
            cv.put(COL_EXP_DATE,             cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DATE)));
            cv.put(COL_EXP_AMOUNT,           cursor.getDouble(cursor.getColumnIndexOrThrow(COL_EXP_AMOUNT)));
            cv.put(COL_EXP_CURRENCY,         cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CURRENCY)));
            cv.put(COL_EXP_TYPE,             cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_TYPE)));
            cv.put(COL_EXP_PAYMENT_METH,     cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_PAYMENT_METH)));
            cv.put(COL_EXP_CLAIMANT,         cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_CLAIMANT)));
            cv.put(COL_EXP_STATUS,           cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_STATUS)));
            cv.put(COL_EXP_DESC,             cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_DESC)));
            cv.put(COL_EXP_LOCATION,         cursor.getString(cursor.getColumnIndexOrThrow(COL_EXP_LOCATION)));
            cv.put(COL_EXP_SYNC_STATUS,      SYNC_SYNCED);
        }
        cursor.close();
        dbRead.close();

        if (cv == null) {
            Log.e("DatabaseHelper", "updateExpenseCloudId: no row found for local id=" + localId + " — doing nothing");
            return;
        }

        // Step 2: atomic delete + insert inside ONE transaction
        SQLiteDatabase dw = getWritableDatabase();
        dw.beginTransaction();
        long insertResult = -1;
        try {
            dw.delete(TABLE_EXPENSES, COL_EXP_ID + " = ?",
                    new String[]{ String.valueOf(localId) });
            insertResult = dw.insert(TABLE_EXPENSES, null, cv);
            if (insertResult == -1) {
                Log.e("DatabaseHelper", "updateExpenseCloudId: *** INSERT FAILED *** returned -1."
                        + "  localId=" + localId + " cloudId=" + cloudId
                        + "  Row was deleted but not re-inserted — DATA LOSS RISK.");
                // DO NOT set transaction successful — rollback the delete
            } else {
                Log.d("DatabaseHelper", "updateExpenseCloudId: SUCCESS."
                        + "  local id=" + localId + " → cloud id=" + cloudId
                        + "  (insert result=" + insertResult + ")");
                dw.setTransactionSuccessful();
            }
        } finally {
            dw.endTransaction();
        }
    }

    public int getUnsyncedExpenseCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_EXPENSES
                        + " WHERE " + COL_EXP_SYNC_STATUS + " = ?",
                new String[]{ SYNC_PENDING });
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    public int getSyncedExpenseCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_EXPENSES
                        + " WHERE " + COL_EXP_SYNC_STATUS + " = ?",
                new String[]{ SYNC_SYNCED });
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    /**
     * Returns the local SQLite row-id for a project, given its Supabase cloud id.
     * After pull-from-cloud, project local ids should match cloud ids because we
     * deleted and re-inserted. Returns -1 if no matching local project exists.
     */
    public long getLocalProjectIdByCloudId(long cloudProjectId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_ID + " FROM " + TABLE_PROJECTS + " WHERE " + COL_ID + " = ?",
                new String[]{ String.valueOf(cloudProjectId) });
        long localId = -1;
        if (cursor.moveToFirst()) localId = cursor.getLong(0);
        cursor.close();
        return localId;
    }

    /**
     * Returns the local SQLite row-id for a project, given its Supabase cloud id,
     * by looking up the project_code first via the projects table pulled from cloud.
     * The projects-from-cloud must be passed in so we can resolve cloud project id
     * → project_code → local row id. Returns -1 if not found.
     */
    public long getLocalProjectIdByCloudIdFromMap(long cloudProjectId,
            List<Map<String, Object>> cloudProjects) {
        for (Map<String, Object> proj : cloudProjects) {
            try {
                if (((Number) proj.get("id")).longValue() == cloudProjectId) {
                    String code = String.valueOf(proj.get("project_code"));
                    // Now find local project with this code
                    SQLiteDatabase db = getReadableDatabase();
                    Cursor cursor = db.rawQuery(
                            "SELECT " + COL_ID + " FROM " + TABLE_PROJECTS
                                    + " WHERE " + COL_PROJECT_CODE + " = ?",
                            new String[]{ code });
                    long localId = -1;
                    if (cursor.moveToFirst()) localId = cursor.getLong(0);
                    cursor.close();
                    return localId;
                }
            } catch (Exception ignored) {}
        }
        return -1;
    }

    // ════════════════════════════════════════════════════════════════════════
    // PULL FROM SUPABASE (replace — cloud is source of truth)
    // ════════════════════════════════════════════════════════════════════════

    /**
     * Insert a project row fetched from Supabase into local SQLite.
     * First deletes ALL local rows with the same project_code to prevent
     * duplicates from accumulating across multiple syncs.
     * Sets sync_status to SYNC_SYNCED so the record won't be re-pushed.
     *
     * @param row Map from Supabase JSON response
     * @return true if a new row was inserted, false if an existing row was updated
     */
    public boolean upsertProjectFromCloud(Map<String, Object> row) {
        String code = safeStr(row.get("project_code"));
        double budget;
        long cloudId;
        try {
            budget = ((Number) row.get("budget")).doubleValue();
            cloudId = ((Number) row.get("id")).longValue();
        } catch (Exception e) {
            budget = 0.0;
            cloudId = -1;
        }

        if (code.trim().isEmpty() || cloudId <= 0) {
            Log.w("DatabaseHelper", "upsertProjectFromCloud: skip invalid row code=" + code
                    + " cloudId=" + cloudId);
            return false;
        }

        List<Long> matchingIds = new ArrayList<>();
        long pendingLocalId = -1;
        SQLiteDatabase checkDb = getReadableDatabase();
        Cursor existing = checkDb.rawQuery(
                "SELECT " + COL_ID + "," + COL_SYNC_STATUS + " FROM " + TABLE_PROJECTS
                        + " WHERE " + COL_PROJECT_CODE + " = ?"
                        + " ORDER BY " + COL_ID + " ASC",
                new String[]{ code });
        while (existing.moveToNext()) {
            long rowId = existing.getLong(0);
            String syncStatus = existing.isNull(1) ? null : existing.getString(1);
            matchingIds.add(rowId);
            if (pendingLocalId == -1 && SYNC_PENDING.equals(syncStatus)) {
                pendingLocalId = rowId;
            }
        }
        existing.close();

        if (pendingLocalId != -1) {
            SQLiteDatabase updDb = getWritableDatabase();
            ContentValues syncCv = new ContentValues();
            syncCv.put(COL_CLOUD_ID, cloudId);
            syncCv.put(COL_SYNC_STATUS, SYNC_SYNCED);
            updDb.update(TABLE_PROJECTS, syncCv,
                    COL_ID + " = ?",
                    new String[]{ String.valueOf(pendingLocalId) });

            ContentValues expCv = new ContentValues();
            expCv.put(COL_EXP_CLOUD_PROJECT_ID, cloudId);
            updDb.update(TABLE_EXPENSES, expCv,
                    COL_EXP_PROJECT_ID + " = ?",
                    new String[]{ String.valueOf(pendingLocalId) });

            Log.d("DatabaseHelper", "upsertProjectFromCloud: preserved pending local project "
                    + code + " (local id=" + pendingLocalId + ") with cloud_id=" + cloudId);
            return false;
        }

        ContentValues cv = new ContentValues();
        cv.put(COL_ID, cloudId);
        cv.put(COL_PROJECT_CODE, code);
        cv.put(COL_NAME, safeStr(row.get("project_name")));
        cv.put(COL_DESCRIPTION, safeStr(row.get("description")));
        cv.put(COL_START_DATE, safeStr(row.get("start_date")));
        cv.put(COL_END_DATE, safeStr(row.get("end_date")));
        cv.put(COL_MANAGER, safeStr(row.get("manager")));
        cv.put(COL_STATUS, safeStr(row.get("status")));
        cv.put(COL_BUDGET, budget);
        cv.put(COL_SPECIAL, safeStr(row.get("special_req")));
        cv.put(COL_CLIENT, safeStr(row.get("client_info")));
        cv.put(COL_SYNC_STATUS, SYNC_SYNCED);
        cv.put(COL_CLOUD_ID, cloudId);

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Cursor canonicalCursor = db.rawQuery(
                    "SELECT 1 FROM " + TABLE_PROJECTS + " WHERE " + COL_ID + " = ?",
                    new String[]{ String.valueOf(cloudId) });
            boolean hasCanonicalRow = canonicalCursor.moveToFirst();
            canonicalCursor.close();

            if (hasCanonicalRow) {
                db.update(TABLE_PROJECTS, cv,
                        COL_ID + " = ?",
                        new String[]{ String.valueOf(cloudId) });
            } else {
                long insertResult = db.insert(TABLE_PROJECTS, null, cv);
                if (insertResult == -1) {
                    throw new IllegalStateException(
                            "upsertProjectFromCloud: failed to insert canonical row for code="
                                    + code + " cloudId=" + cloudId);
                }
            }

            ContentValues moveExpenseCv = new ContentValues();
            moveExpenseCv.put(COL_EXP_PROJECT_ID, cloudId);
            moveExpenseCv.put(COL_EXP_CLOUD_PROJECT_ID, cloudId);

            for (Long localId : matchingIds) {
                if (localId == null || localId == cloudId) {
                    continue;
                }
                db.update(TABLE_EXPENSES, moveExpenseCv,
                        COL_EXP_PROJECT_ID + " = ?",
                        new String[]{ String.valueOf(localId) });
                db.delete(TABLE_PROJECTS, COL_ID + " = ?",
                        new String[]{ String.valueOf(localId) });
            }

            ContentValues backfillExpenseCv = new ContentValues();
            backfillExpenseCv.put(COL_EXP_CLOUD_PROJECT_ID, cloudId);
            db.update(TABLE_EXPENSES, backfillExpenseCv,
                    COL_EXP_PROJECT_ID + " = ?",
                    new String[]{ String.valueOf(cloudId) });

            db.setTransactionSuccessful();
            Log.d("DatabaseHelper", "upsertProjectFromCloud: stored code=" + code
                    + " as local/cloud id=" + cloudId
                    + " after consolidating " + matchingIds.size() + " matching local row(s)");
            return matchingIds.isEmpty() && !hasCanonicalRow;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Updates the cloud_id and sync_status of a local project after it has been
     * successfully pushed to Supabase. The returned cloud id replaces the local id.
     *
     * @param localId   The current local SQLite row id
     * @param cloudId   The Supabase cloud id returned from the POST response
     */
    public void updateProjectCloudId(long localId, long cloudId) {
        // Replace the negative-local-id project row with one keyed to its Supabase
        // cloud id, preserving all child expenses.  The critical ordering is:
        //   1. Ensure the new parent row exists locally
        //   2. Migrate child expense FKs to that new parent
        //   3. Delete the old parent row
        //
        // SQLite foreign keys are enforced immediately, so updating child rows to a
        // parent id that does not exist yet will crash with SQLITE_CONSTRAINT_FOREIGNKEY.
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_PROJECTS + " WHERE " + COL_ID + " = ?",
                new String[]{ String.valueOf(localId) });
        ContentValues cv = null;
        if (cursor.moveToFirst()) {
            cv = new ContentValues();
            cv.put(COL_ID,           cloudId);
            cv.put(COL_PROJECT_CODE, cursor.getString(cursor.getColumnIndexOrThrow(COL_PROJECT_CODE)));
            cv.put(COL_NAME,         cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)));
            cv.put(COL_DESCRIPTION,  cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)));
            cv.put(COL_START_DATE,   cursor.getString(cursor.getColumnIndexOrThrow(COL_START_DATE)));
            cv.put(COL_END_DATE,     cursor.getString(cursor.getColumnIndexOrThrow(COL_END_DATE)));
            cv.put(COL_MANAGER,      cursor.getString(cursor.getColumnIndexOrThrow(COL_MANAGER)));
            cv.put(COL_STATUS,       cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS)));
            cv.put(COL_BUDGET,       cursor.getDouble(cursor.getColumnIndexOrThrow(COL_BUDGET)));
            cv.put(COL_SPECIAL,      cursor.getString(cursor.getColumnIndexOrThrow(COL_SPECIAL)));
            cv.put(COL_CLIENT,       cursor.getString(cursor.getColumnIndexOrThrow(COL_CLIENT)));
            cv.put(COL_SYNC_STATUS,  SYNC_SYNCED);
            cv.put(COL_CLOUD_ID,     cloudId);
        }
        cursor.close();

        if (cv != null) {
            SQLiteDatabase dw = getWritableDatabase();
            dw.beginTransaction();
            try {
                // Step 1 — insert/update the replacement parent row first so the FK
                // target exists before we repoint any child expenses at it.
                Cursor existingCloudRow = dw.rawQuery(
                        "SELECT 1 FROM " + TABLE_PROJECTS + " WHERE " + COL_ID + " = ?",
                        new String[]{ String.valueOf(cloudId) });
                boolean hasCloudRow = existingCloudRow.moveToFirst();
                existingCloudRow.close();

                if (hasCloudRow) {
                    dw.update(TABLE_PROJECTS, cv, COL_ID + " = ?",
                            new String[]{ String.valueOf(cloudId) });
                } else {
                    long insertResult = dw.insert(TABLE_PROJECTS, null, cv);
                    if (insertResult == -1) {
                        throw new IllegalStateException(
                                "updateProjectCloudId: failed to insert replacement row for cloud id="
                                        + cloudId + " from local id=" + localId);
                    }
                }

                // Step 2 — migrate expense FKs to the new parent row.
                // Both COL_EXP_PROJECT_ID and COL_EXP_CLOUD_PROJECT_ID are set to
                // cloudId so subsequent syncs always resolve the FK correctly.
                ContentValues expCv = new ContentValues();
                expCv.put(COL_EXP_PROJECT_ID,       cloudId);
                expCv.put(COL_EXP_CLOUD_PROJECT_ID, cloudId);
                dw.update(TABLE_EXPENSES, expCv,
                        COL_EXP_PROJECT_ID + " = ?",
                        new String[]{ String.valueOf(localId) });

                // Step 3 — delete old local project row after children no longer point at it.
                if (localId != cloudId) {
                    dw.delete(TABLE_PROJECTS, COL_ID + " = ?",
                            new String[]{ String.valueOf(localId) });
                }

                dw.setTransactionSuccessful();
            } finally {
                dw.endTransaction();
            }
        }
    }

    /**
     * Insert or update an expense row fetched from Supabase into local SQLite.
     *
     * MATCHING LOGIC (mirrors projects exactly):
     *  1. Match by local `id` == Supabase cloud expense id.
     *     If the local row has sync_status=pending → backfill cloud_project_id,
     *       preserve pending status (unsent local data must not be overwritten).
     *     If synced → replace with fresh cloud data.
     *  2. No local match → INSERT new row with local id = Supabase cloud id,
     *       project_id = -1 (or resolved local FK). Marked synced.
     *
     * sync_status behaviour:
     * Pulled expenses are marked SYNC_SYNCED. They already exist in Supabase —
     * re-pushing them would create duplicates on the next sync.
     * Only local-only pending rows are preserved as pending.
     *
     * @param row Map from Supabase JSON response
     * @param localProjectId Pre-resolved local project row id (may be -1 if project not yet synced)
     * @return true if a new row was inserted, false if an existing row was updated
     */
    public boolean upsertExpenseFromCloud(Map<String, Object> row, long localProjectId) {
        long cloudExpenseId;
        try {
            cloudExpenseId = ((Number) row.get("id")).longValue();
        } catch (Exception e) {
            cloudExpenseId = -1;
        }

        Log.d("DatabaseHelper", "upsertExpenseFromCloud: checking cloud expense id=" + cloudExpenseId
                + " (project_id=" + localProjectId + ")");

        long cloudProjectId;
        try {
            cloudProjectId = ((Number) row.get("project_id")).longValue();
        } catch (Exception e) {
            cloudProjectId = -1;
        }

        double amount;
        try {
            amount = ((Number) row.get("amount")).doubleValue();
        } catch (Exception e) {
            amount = 0.0;
        }

        // Resolve local project: pre-resolved value first, then fallback lookup.
        long resolvedProjectId = localProjectId;
        if (resolvedProjectId < 0) {
            resolvedProjectId = getLocalProjectIdByCloudId(cloudProjectId);
        }

        if (resolvedProjectId < 0) {
            Log.w("DatabaseHelper", "upsertExpenseFromCloud: SKIP — no local project found "
                    + "for expense cloud_id=" + cloudExpenseId + " (cloud project_id=" + cloudProjectId
                    + "). This expense belongs to a project created in MAUI or another app. "
                    + "It will sync once that project exists in this app.");
            return false;
        }

        ContentValues cv = new ContentValues();
        // cloud_project_id is what syncExpenseToCloud() reads first when resolving the Supabase project id
        cv.put(COL_EXP_CLOUD_PROJECT_ID, cloudProjectId);
        cv.put(COL_EXP_PROJECT_ID,        resolvedProjectId);
        cv.put(COL_EXP_CODE,             Expense.normalizeExpenseCode(safeStr(row.get("expense_code"))));
        cv.put(COL_EXP_DATE,             safeStr(row.get("expense_date")));
        cv.put(COL_EXP_AMOUNT,           amount);
        cv.put(COL_EXP_CURRENCY,         safeStr(row.get("currency")));
        cv.put(COL_EXP_TYPE,             safeStr(row.get("expense_type")));
        cv.put(COL_EXP_PAYMENT_METH,     safeStr(row.get("payment_method")));
        cv.put(COL_EXP_CLAIMANT,         safeStr(row.get("claimant")));
        cv.put(COL_EXP_STATUS,           safeStr(row.get("payment_status")));
        cv.put(COL_EXP_DESC,             safeStr(row.get("description")));
        cv.put(COL_EXP_LOCATION,         safeStr(row.get("location")));
        cv.put(COL_EXP_SYNC_STATUS,      SYNC_SYNCED);

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            // ── Step 1: Match by local id == Supabase cloud expense id ─────────
            Cursor byId = db.rawQuery(
                    "SELECT " + COL_EXP_SYNC_STATUS + " FROM " + TABLE_EXPENSES
                            + " WHERE " + COL_EXP_ID + " = ?",
                    new String[]{ String.valueOf(cloudExpenseId) });

            if (byId.moveToFirst()) {
                String existingSync = byId.getString(0);
                byId.close();
                // Always backfill cloud_project_id on existing rows so push-phase
                // FK resolution works regardless of whether the row is synced or pending.
                ContentValues backfillCv = new ContentValues();
                backfillCv.put(COL_EXP_CLOUD_PROJECT_ID, cloudProjectId);
                if (row.get("expense_code") != null) {
                    backfillCv.put(COL_EXP_CODE, Expense.normalizeExpenseCode(safeStr(row.get("expense_code"))));
                }
                db.update(TABLE_EXPENSES, backfillCv,
                        COL_EXP_ID + " = ?",
                        new String[]{ String.valueOf(cloudExpenseId) });

                if (SYNC_PENDING.equals(existingSync)) {
                    // Local pending expense exists with this id → preserve pending
                    // status and all local data (amount, type, claimant, etc.).
                    // The cloud data is newer but the user's local edits must not be
                    // overwritten — they will push to cloud on the next sync.
                    Log.d("DatabaseHelper", "upsertExpenseFromCloud: BACKFILL cloud_project_id="
                            + cloudProjectId + " on pending expense id=" + cloudExpenseId
                            + ". Pending status preserved — local data will push on next sync.");
                    db.setTransactionSuccessful();
                    return false;
                }
                // Exists and not pending (synced/failed) → replace with fresh cloud data
                db.update(TABLE_EXPENSES, cv,
                        COL_EXP_ID + " = ?",
                        new String[]{ String.valueOf(cloudExpenseId) });
                Log.d("DatabaseHelper", "upsertExpenseFromCloud: REPLACE synced expense id=" + cloudExpenseId);
                db.setTransactionSuccessful();
                return false;
            }
            byId.close();

            // ── Step 2: No existing row — INSERT new row ─────────────────────
            cv.put(COL_EXP_ID, cloudExpenseId);  // use cloud id as local PK for cloud-sourced rows
            db.insert(TABLE_EXPENSES, null, cv);
            Log.d("DatabaseHelper", "upsertExpenseFromCloud: INSERT new cloud_id=" + cloudExpenseId
                    + " local project_id=" + resolvedProjectId);
            db.setTransactionSuccessful();
            return true;

        } finally {
            db.endTransaction();
        }
    }

    /**
     * Safely returns a column value as a non-null String (empty string if null).
     */
    private String safeStr(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
