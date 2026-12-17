#!/system/bin/sh
# hannibomb - Quick Action Trigger

MODDIR="${0%/*}"
[ "$MODDIR" = "$0" ] && MODDIR="/data/adb/modules/hannibomb"

for bin in \
  "/system/bin/hannibombctl" \
  "/data/adb/ksu/bin/hannibombctl" \
  "/data/adb/ap/bin/hannibombctl" \
  "$MODDIR/system/bin/hannibombctl"; do
  if [ -x "$bin" ]; then
    exec "$bin" restart
  fi
done

if command -v hannibombctl >/dev/null 2>&1; then
  exec hannibombctl restart
fi

echo "ERROR: hannibombctl binary not found" >&2
exit 1
