#!/usr/bin/env bash
# Script backup DB tự động hàng ngày + giữ bản lưu 30 ngày + sẵn sàng đồng bộ lên S3/Cloudflare R2
# Cron gợi ý (chạy lúc 03:00 sáng mỗi ngày):
# 0 3 * * * /path/to/scripts/backup-db.sh >> /var/log/tuition-backup.log 2>&1

set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-./backups}"
CONTAINER_NAME="${MYSQL_CONTAINER:-tuition-mysql}"
DB_NAME="${DB_NAME:-tuition_db}"
DB_USER="${DB_USERNAME:-root}"
DB_PASS="${MYSQL_ROOT_PASSWORD:-}"
RETENTION_DAYS="${RETENTION_DAYS:-30}"

TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
OUT_FILE="${BACKUP_DIR}/tuition_${TIMESTAMP}.sql.gz"

mkdir -p "${BACKUP_DIR}"

echo "[$(date)] Starting backup for ${DB_NAME}..."
docker exec "${CONTAINER_NAME}" mysqldump \
  --single-transaction \
  --routines \
  --triggers \
  --quick \
  -u "${DB_USER}" -p"${DB_PASS}" "${DB_NAME}" | gzip > "${OUT_FILE}"

echo "[$(date)] Backup created: ${OUT_FILE}"

# Tùy chọn: đồng bộ lên Cloudflare R2 / AWS S3 nếu đã cấu hình aws-cli
# aws s3 cp "${OUT_FILE}" "s3://your-tuition-backups/daily/" --endpoint-url "${S3_ENDPOINT:-}"

# Xóa các bản backup cũ hơn RETENTION_DAYS ngày
find "${BACKUP_DIR}" -type f -name "tuition_*.sql.gz" -mtime +"${RETENTION_DAYS}" -delete
echo "[$(date)] Cleanup completed (retention=${RETENTION_DAYS} days)."
