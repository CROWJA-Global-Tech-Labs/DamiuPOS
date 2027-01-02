#!/usr/bin/env bash
# Build a signed release APK and publish it to the fleet (dashboard.airfrez.com) — no args.
#
# Bumps versionCode/versionName in app/build.gradle FIRST, then mirrors
# AdminController::publishVersion exactly (server-side, via SSH + tinker) instead of using the
# browser upload form: uploads the APK bytes to storage/app/public/apk/, then inserts the
# AppVersion row (mandatory=true, target_devices=null → ALL live devices get the forced update
# popup on next poll). Verifies the published file's SHA-256 matches the local build byte-for-byte
# before declaring success.
#
# WHY THE VERSION BUMP MATTERS: the phone decides "update needed" by comparing APK SHA-256, so an
# update would fire even without it — but the DASHBOARD groups devices by the `app_version_code`
# each phone reports from its APK manifest (DeviceController::index / Kontrol Versi). Shipping
# every build as the same versionCode makes all releases indistinguishable there, and disabling
# "a version" would hit every build ever shipped. Android also refuses to install an APK whose
# versionCode is LOWER than the installed one.
#
# RILIS DOBEL: beberapa sesi bisa menerbitkan bersamaan (1.4.453 pernah terbit dua kali, selisih satu
# menit). Sebelum membangun, skrip mengambil kunci di server dan menolak nomor versi yang sudah terbit.
#
# Usage: scripts/publish-apk.sh          terbitkan
#        scripts/publish-apk.sh --cek    periksa saja apakah boleh terbit; tidak membangun atau mengubah apa pun
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# Gradle 8.13 (this project's wrapper) can't run its Groovy build-script compiler on JDK 24+
# ("Unsupported class file major version 69" on JDK 25) — pin to a known-compatible JDK if the
# system JAVA_HOME/PATH java is too new, instead of failing the whole publish. Untracked (script-
# local), so it doesn't bake one machine's absolute JDK path into the versioned gradle.properties.
if command -v java >/dev/null 2>&1; then
    JAVA_MAJOR="$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)"
    if [ -n "$JAVA_MAJOR" ] && [ "$JAVA_MAJOR" -ge 24 ]; then
        for CANDIDATE in "$HOME/.jdks/temurin-17.0.18" "$HOME/.jdks/jbr-17.0.14" \
                "/c/Program Files/Android/Android Studio/jbr"; do
            if [ -x "$CANDIDATE/bin/java" ]; then
                export JAVA_HOME="$CANDIDATE"
                echo "JDK sistem terlalu baru untuk Gradle 8.13 (major $JAVA_MAJOR) — pakai $JAVA_HOME"
                break
            fi
        done
    fi
fi

SSH_PORT=65002
SSH_HOST="u387533081@62.72.50.17"
REMOTE_LARAVEL="domains/damiupos.hantechno.my.id/laravel"
PUBLIC_BASE="https://dashboard.airfrez.com"
APK_LOCAL="app/build/outputs/apk/release/app-release.apk"
GRADLE_FILE="app/build.gradle"
REMOTE_PHP="/opt/alt/php82/usr/bin/php"

CEK_SAJA=0
case "${1:-}" in
    "") ;;
    --cek) CEK_SAJA=1 ;;
    *) echo "ERROR: pilihan tidak dikenal: $1 (hanya --cek)." >&2; exit 1 ;;
esac

# ---- Kunci rilis di server ------------------------------------------------------------------
# Satu folder = satu rilis yang sedang berjalan; flock membuat ambil dan lepas tidak bisa bersela.
# Kunci yang lebih tua dari 30 menit dianggap milik proses yang mati, jadi boleh diambil alih.
LOCK_TOKEN="$(date +%s)-$$-$RANDOM"
LOCK_HELD=0
server() { ssh -p "$SSH_PORT" "$SSH_HOST" "$@"; }
kunci() {   # $1 = ambil|lepas, $2 = keterangan pemegang
    tr -d '\r' <<'REMOTE' | server "flock -w 20 ~/.apk-rilis.mutex bash -s -- $1 $LOCK_TOKEN '$(printf '%s' "${2:-}" | tr -cd 'A-Za-z0-9 ._:/()-')'"
d=~/.apk-rilis.lock
if [ "$1" = lepas ]; then
    [ "$(cat "$d/token" 2>/dev/null)" = "$2" ] && rm -rf "$d"
    exit 0
fi
if [ -d "$d" ]; then
    umur=$(( $(date +%s) - $(stat -c %Y "$d") ))
    if [ "$umur" -lt 1800 ]; then
        echo "Mulai $((umur / 60)) menit lalu: $(cat "$d/pemegang" 2>/dev/null)"
        exit 0
    fi
    rm -rf "$d"
fi
mkdir "$d" && printf '%s' "$2" > "$d/token" && printf '%s' "$3" > "$d/pemegang" && echo KUNCI_OK
REMOTE
}
lepas_kunci() {
    [ "$LOCK_HELD" = "1" ] || return 0
    LOCK_HELD=0
    kunci lepas || echo "WARNING: kunci rilis di server belum terlepas; lepas sendiri sesudah 30 menit." >&2
}
# Nomor versi tertinggi yang pernah terbit, dari label "1.4.453 (1471) · ..." (unggahan lewat web tidak bernomor).
PHP_TERBIT='$terbit = (int) \App\Models\AppVersion::pluck("version_name")->map(fn ($n) => preg_match("/\((\d+)\)/", (string) $n, $m) ? (int) $m[1] : 0)->max();'

# ---- Bump versionCode (+1) & versionName (last numeric segment +1) --------------------------
read_version_code() { sed -n 's/^[[:space:]]*versionCode[[:space:]]\+\([0-9]\+\).*/\1/p' "$GRADLE_FILE" | head -1; }
read_version_name() { sed -n 's/^[[:space:]]*versionName[[:space:]]\+"\([^"]*\)".*/\1/p' "$GRADLE_FILE" | head -1; }

OLD_CODE="$(read_version_code)"
OLD_NAME="$(read_version_name)"
if [ -z "$OLD_CODE" ] || [ -z "$OLD_NAME" ]; then
    echo "ERROR: tidak bisa membaca versionCode/versionName dari $GRADLE_FILE — dibatalkan." >&2
    exit 1
fi

NEW_CODE=$((OLD_CODE + 1))
# Naikkan segmen angka TERAKHIR pada versionName ("1.4.12" → "1.4.13"). Format non-standar yang
# tidak diakhiri angka dibiarkan apa adanya (hanya versionCode yang naik) agar tak merusak label.
if [[ "$OLD_NAME" =~ ^(.*[^0-9])?([0-9]+)$ ]]; then
    NEW_NAME="${BASH_REMATCH[1]}$(( BASH_REMATCH[2] + 1 ))"
else
    NEW_NAME="$OLD_NAME"
    echo "!! versionName \"$OLD_NAME\" tidak diakhiri angka — hanya versionCode yang dinaikkan." >&2
fi

# Rollback otomatis versi bila build/terbit GAGAL, supaya build.gradle tidak meninggalkan versi
# "phantom" (dinaikkan tapi tak pernah terbit → run berikutnya naik lagi, muncul lubang di riwayat).
# Dipasang lewat trap EXIT: apa pun penyebab keluar sebelum PUBLISH_OK=1 (build gagal, upload gagal,
# SHA beda, URL tak reachable) mengembalikan versi ke nilai lama. Hanya terbit sukses yang menahannya.
VERSION_BUMPED=0
PUBLISH_OK=0
restore_version_on_fail() {
    local status=$?
    if [ "$VERSION_BUMPED" = "1" ] && [ "$PUBLISH_OK" != "1" ]; then
        sed -i "s/^\([[:space:]]*versionCode[[:space:]]\+\)$NEW_CODE\b/\1$OLD_CODE/" "$GRADLE_FILE"
        sed -i "s/^\([[:space:]]*versionName[[:space:]]\+\)\"$NEW_NAME\"/\1\"$OLD_NAME\"/" "$GRADLE_FILE"
        echo "" >&2
        echo "↩︎  Gagal sebelum terbit — versi dikembalikan ke $OLD_NAME ($OLD_CODE). Perbaiki lalu jalankan lagi;" >&2
        echo "    versi akan naik SEKALI ke $NEW_NAME ($NEW_CODE) saat build+terbit benar-benar sukses." >&2
    fi
    lepas_kunci
    return $status
}
trap restore_version_on_fail EXIT

echo "==> Memeriksa rilis lain dan versi yang sudah terbit…"
LOCK_HELD=1   # dilepas oleh trap EXIT; pelepasan hanya berlaku untuk token milik proses ini
KUNCI="$(kunci ambil "versi $NEW_NAME ($NEW_CODE), $(hostname), $ROOT")" \
    || { echo "ERROR: tidak bisa mengambil kunci rilis di server. Tidak ada yang diterbitkan." >&2; exit 1; }
if [ "$KUNCI" != "KUNCI_OK" ]; then
    LOCK_HELD=0
    echo "ERROR: APK sedang diterbitkan sesi lain. $KUNCI" >&2
    echo "       Tidak ada yang diterbitkan. Tunggu sampai selesai, lalu lihat apakah perubahanmu sudah ikut." >&2
    exit 1
fi
TERBIT="$(server "cd ${REMOTE_LARAVEL} && ${REMOTE_PHP} artisan tinker --execute='${PHP_TERBIT} echo \"TERBIT=\".\$terbit;'" 2>/dev/null \
    | sed -n 's/.*TERBIT=\([0-9]\+\).*/\1/p' | tail -1)" || true
if [ -z "$TERBIT" ]; then
    echo "ERROR: tidak bisa membaca versi yang sudah terbit dari server. Tidak ada yang diterbitkan." >&2
    exit 1
fi
if [ "$TERBIT" -ge "$NEW_CODE" ]; then
    echo "ERROR: $NEW_NAME ($NEW_CODE) tidak bisa diterbitkan, di server sudah ada versi bernomor $TERBIT." >&2
    echo "       Ambil master terbaru dulu: kenaikan versinya mungkin sudah di-merge sesi lain." >&2
    exit 1
fi
echo "    Boleh terbit: $NEW_NAME ($NEW_CODE). Yang tertinggi di server: $TERBIT."
if [ "$CEK_SAJA" = "1" ]; then
    exit 0
fi

echo "==> Menaikkan versi: $OLD_NAME ($OLD_CODE) → $NEW_NAME ($NEW_CODE)"
sed -i "s/^\([[:space:]]*versionCode[[:space:]]\+\)$OLD_CODE\b/\1$NEW_CODE/" "$GRADLE_FILE"
sed -i "s/^\([[:space:]]*versionName[[:space:]]\+\)\"$OLD_NAME\"/\1\"$NEW_NAME\"/" "$GRADLE_FILE"
VERSION_BUMPED=1

# Verifikasi tulisan benar-benar terjadi — sed yang tak cocok pola TIDAK error, jadi tanpa cek ini
# skrip bisa diam-diam mem-build & menerbitkan versi LAMA (persis bug yang diperbaiki di sini).
GOT_CODE="$(read_version_code)"
GOT_NAME="$(read_version_name)"
if [ "$GOT_CODE" != "$NEW_CODE" ] || [ "$GOT_NAME" != "$NEW_NAME" ]; then
    echo "ERROR: gagal menulis versi baru ke $GRADLE_FILE (terbaca: $GOT_NAME / $GOT_CODE)." >&2
    echo "       Periksa format baris versionCode/versionName; tidak ada yang diterbitkan." >&2
    exit 1
fi

echo "==> Building signed release APK…"
if ! ./gradlew assembleRelease -q; then
    echo "ERROR: build gagal. Versi dikembalikan otomatis ke $OLD_NAME ($OLD_CODE) (lihat di bawah)." >&2
    exit 1
fi

if [ ! -f "$APK_LOCAL" ]; then
    echo "ERROR: $APK_LOCAL not found after build." >&2
    exit 1
fi

# Gradle happily produces an UNSIGNED apk when local.properties is missing
# RELEASE_STORE_FILE (signingConfigs.release just ends up empty) — Android then rejects the
# install on every device with "paket tampaknya tidak valid", but nothing above this point
# would have caught it. jarsigner -verify is the same check `pm install` effectively does.
echo "==> Verifying APK signature…"
if ! jarsigner -verify "$APK_LOCAL" >/dev/null 2>&1; then
    echo "ERROR: $APK_LOCAL is NOT signed (or signature invalid) — refusing to publish." >&2
    echo "       Cek local.properties: RELEASE_STORE_FILE/RELEASE_KEY_ALIAS/dst harus terisi benar." >&2
    exit 1
fi

LOCAL_SHA="$(sha256sum "$APK_LOCAL" | cut -d' ' -f1)"
LOCAL_SIZE="$(stat -c%s "$APK_LOCAL" 2>/dev/null || stat -f%z "$APK_LOCAL")"
TS="$(date +%Y%m%d-%H%M%S)"
REMOTE_NAME="app-${TS}.apk"
REMOTE_PATH="${REMOTE_LARAVEL}/storage/app/public/apk/${REMOTE_NAME}"

echo "==> Built: $APK_LOCAL"
echo "    size=${LOCAL_SIZE} bytes  sha256=${LOCAL_SHA}"

echo "==> Uploading to server (${REMOTE_NAME})…"
scp -P "$SSH_PORT" "$APK_LOCAL" "${SSH_HOST}:${REMOTE_PATH}"

echo "==> Publishing AppVersion row (mandatory, all devices)…"
# Diperiksa lagi tepat sebelum terbit: salinan lama skrip ini di worktree lain belum mengenal kunci.
HASIL="$(server "cd ${REMOTE_LARAVEL} && ${REMOTE_PHP} artisan tinker --execute='
${PHP_TERBIT}
\$pemegang = (string) @file_get_contents(getenv(\"HOME\").\"/.apk-rilis.lock/token\");
if (\$terbit >= ${NEW_CODE} || \$pemegang !== \"${LOCK_TOKEN}\") {
    @unlink(storage_path(\"app/public/apk/${REMOTE_NAME}\"));
    echo \$terbit >= ${NEW_CODE} ? \"DITOLAK: di server sudah ada versi bernomor \".\$terbit : \"DITOLAK: kunci rilis sudah diambil sesi lain\";
    return;
}
\$path = \"apk/${REMOTE_NAME}\";
\$sha = hash_file(\"sha256\", storage_path(\"app/public/\".\$path));
\$apkUrl = url(\\Illuminate\\Support\\Facades\\Storage::disk(\"public\")->url(\$path)).\"?v=\".time();
\$label = \"${NEW_NAME} (${NEW_CODE}) · \".now()->format(\"d M Y H:i\");
\\App\\Models\\AppVersion::query()->update([\"is_current\" => false]);
\$v = \\App\\Models\\AppVersion::create([
    \"version_code\" => max(time(), (int) (\\App\\Models\\AppVersion::max(\"version_code\") ?? 0) + 1),
    \"version_name\" => \$label,
    \"apk_url\" => \$apkUrl,
    \"apk_sha256\" => \$sha,
    \"mandatory\" => true,
    \"is_current\" => true,
    \"published_at\" => now(),
    \"published_by\" => 1,
    \"target_devices\" => null,
]);
echo \"PUBLISHED id=\".\$v->id.\" name=\".\$v->version_name.\" sha=\".\$sha.\"\n\";
echo \"URL=\".\$v->apk_url.\"\n\";
' 2>&1 | grep -v deprecated")" || true
echo "$HASIL"
if ! grep -q "PUBLISHED id=" <<< "$HASIL"; then
    echo "ERROR: APK tidak terbit (lihat pesan di atas). Kalau pesannya kosong, cek Kontrol Versi di dashboard sebelum mengulang." >&2
    exit 1
fi

PUBLIC_URL="${PUBLIC_BASE}/storage/apk/${REMOTE_NAME}"
echo "==> Verifying published file (SHA-256 + reachability)…"
REMOTE_SHA="$(ssh -p "$SSH_PORT" "$SSH_HOST" "sha256sum ${REMOTE_PATH} | cut -d' ' -f1")"

if [ "$REMOTE_SHA" != "$LOCAL_SHA" ]; then
    echo "ERROR: SHA-256 mismatch! local=${LOCAL_SHA} remote=${REMOTE_SHA}" >&2
    exit 1
fi

HTTP_STATUS="$(curl -s -o /dev/null -w '%{http_code}' "$PUBLIC_URL")"
if [ "$HTTP_STATUS" != "200" ]; then
    echo "ERROR: public URL not reachable (HTTP ${HTTP_STATUS}): ${PUBLIC_URL}" >&2
    exit 1
fi

# Sukses penuh: tahan kenaikan versi (trap EXIT tidak akan mengembalikannya).
PUBLISH_OK=1

# Catat rilisnya untuk menu Perubahan Sistem. APK-nya sudah terbit, jadi kegagalan di sini hanya peringatan.
bash scripts/catat-perubahan.sh rilis mobile "$NEW_NAME" \
    || echo "WARNING: rilis belum tercatat. Ulangi: bash scripts/catat-perubahan.sh rilis mobile $NEW_NAME" >&2

echo ""
echo "✅ Published and verified — SHA-256 match, HTTP 200."
echo "   Versi   : ${NEW_NAME} (${NEW_CODE})   [sebelumnya ${OLD_NAME} (${OLD_CODE})]"
echo "   URL     : ${PUBLIC_URL}"
echo "   Every live device gets the mandatory-update popup on its next poll."
echo ""
echo "ℹ️  ${GRADLE_FILE} sudah diubah ke versi baru — commit perubahan itu supaya"
echo "    riwayat versi di repo cocok dengan yang beredar di perangkat."
echo "ℹ️  Jangan lupa catat perubahannya: scripts/catat-perubahan.sh (lihat CLAUDE.md)."
