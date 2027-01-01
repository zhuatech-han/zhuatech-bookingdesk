#!/bin/sh
# 知华科技 · https://www.zhuatech.cn/
set -eu
case "${COMPOSE_PROJECT_NAME:-}" in bd19*) ;; *) exit 2 ;; esac
: "${RESTORE_PORT:=18679}"
source_project=$COMPOSE_PROJECT_NAME
destination=${source_project}restore
export COMPOSE_PROJECT_NAME="$source_project"
dump=$(node scripts/database.js backup)
WEB_PORT="$RESTORE_PORT" node scripts/init-env.js .env.recovery
export COMPOSE_PROJECT_NAME="$destination" COMPOSE_ENV_FILES=.env.recovery
docker compose up -d --wait mysql
node scripts/database.js restore-new "$dump"
if node scripts/database.js restore-new "$dump" >review/v3/deny.log 2>&1; then exit 1; fi
grep '仅可恢复到全新数据库' review/v3/deny.log
docker compose -p "$destination" up -d --wait --no-build mysql
for service in backend web; do
 docker tag "$source_project-$service:latest" "$destination-$service:latest"
done
docker compose up -d --wait --no-build
RESTORE_PORT="$RESTORE_PORT" node test/compare.js
