#!/bin/bash
# ============================================================
# 测试数据库重置脚本（Bash 版）
# 用途：清空 bike_assembly_mes 数据库并重新初始化
# 用法：bash sql/test/reset_test_database.sh
# ============================================================

MYSQL="/c/Program Files/MySQL/MySQL Server 8.0/bin/mysql"
DB_USER="root"
DB_PASS="123456"
DB_NAME="bike_assembly_mes"
SQL_DIR="$(cd "$(dirname "$0")/.." && pwd)"

echo "=== Resetting database: $DB_NAME ==="

# Step 1: Drop all tables and recreate from init.sql
echo "Step 1: Running init.sql..."
"$MYSQL" -u "$DB_USER" -p"$DB_PASS" "$DB_NAME" < "$SQL_DIR/init.sql" 2>&1
if [ $? -ne 0 ]; then
    echo "ERROR: init.sql failed"
    exit 1
fi

# Step 2: Run all migrations in order
MIGRATIONS=(
    "migration_add_menu_fields.sql"
    "migration_add_wechat_fields.sql"
    "migration_jimureport.sql"
    "migration_password_policy.sql"
    "migration_refresh_token.sql"
    "migration_rbac.sql"
    "migration_rbac_backfill.sql"
    "migration_rbac_test_accounts.sql"
    "migration_state_machine.sql"
    "migration_v3.4_workflow_state_machine.sql"
    "migration_v3.5_state_machine_fix.sql"
    "migration_v3.5_permission_backfill.sql"
)

for migration in "${MIGRATIONS[@]}"; do
    echo "Step: Running $migration..."
    "$MYSQL" -u "$DB_USER" -p"$DB_PASS" "$DB_NAME" < "$SQL_DIR/$migration" 2>&1
    if [ $? -ne 0 ]; then
        echo "WARNING: $migration had errors (may be expected if already applied)"
    fi
done

echo ""
echo "=== Database reset completed ==="
echo "Verifying tables..."
"$MYSQL" -u "$DB_USER" -p"$DB_PASS" "$DB_NAME" -e "SHOW TABLES;" 2>&1 | grep -v "Warning"
