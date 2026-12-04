#!/usr/bin/env bash
# Restart FEMSQ Boot with PART master–detail classes (overlay + FE static).
set -euo pipefail
ROOT=/home/alex/projects/java/spring/vue/femsq/code
WEB="$ROOT/femsq-backend/femsq-web"
DB_CLS="$ROOT/femsq-backend/femsq-database/target/classes"
WEB_CLS="$WEB/target/classes"
DIST="$ROOT/.fe-build-md/dist"
LOG="$ROOT/logs/boot-part-md.log"

mkdir -p "$ROOT/logs"
# Overlay database classes onto web CP (first entry)
mkdir -p "$WEB_CLS/com/femsq"
cp -a "$DB_CLS/com/femsq/database" "$WEB_CLS/com/femsq/"
# FE static
if [[ -d "$DIST" ]]; then
  rm -rf "$WEB_CLS/static"
  mkdir -p "$WEB_CLS/static"
  cp -a "$DIST/." "$WEB_CLS/static/"
fi
# Prefer m2 jar update when writable
DB_JAR="$ROOT/femsq-backend/femsq-database/target/femsq-database-0.1.0.413-SNAPSHOT.jar"
M2_DB="$HOME/.m2/repository/com/femsq/femsq-database/0.1.0.413-SNAPSHOT/femsq-database-0.1.0.413-SNAPSHOT.jar"
if [[ -f "$DB_JAR" ]]; then
  cp -f "$DB_JAR" "$M2_DB" 2>/dev/null || true
fi

pkill -f 'com.femsq.web.FemsqWebApplication' 2>/dev/null || true
pkill -f 'spring-boot:run' 2>/dev/null || true
sleep 2
fuser -k 8080/tcp 2>/dev/null || true
fuser -k 8081/tcp 2>/dev/null || true
sleep 1

cd "$WEB"
nohup mvn spring-boot:run -Dskip.npm=true -Dskip.installnodenpm=true \
  -Dspring-boot.run.jvmArguments='-Dfile.encoding=UTF-8' \
  > "$LOG" 2>&1 &
echo "started pid $! log=$LOG"
