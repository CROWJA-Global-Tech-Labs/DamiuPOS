#!/usr/bin/env bash
# Catatan perubahan sistem DAMIU (web + HP) ke dashboard, menu Perubahan Sistem. Aturan dan format: docs/CATATAN_PERUBAHAN.md
# di repo DAMIUPOS-Online. Berkas ini ada di kedua repo dan isinya sama; ubah keduanya sekaligus.
#
#   scripts/catat-perubahan.sh baru <slug>             buat folder contoh di folder sementara, lalu isi catatan.md-nya
#   scripts/catat-perubahan.sh cek <folder>            periksa saja (di server), tidak menyimpan
#   scripts/catat-perubahan.sh simpan <folder>         simpan; kirim ulang slug yang sama = memperbarui
#   scripts/catat-perubahan.sh kurang                  perubahan yang sudah dirilis tetapi belum dicatat
#   scripts/catat-perubahan.sh rilis <web|mobile> [versi]   dipanggil otomatis oleh skrip deploy dan rilis APK
set -euo pipefail

SSH_PORT=65002
SSH_HOST="u387533081@62.72.50.17"
APP_DIR="/home/u387533081/domains/damiupos.hantechno.my.id/laravel"
PHP="/opt/alt/php82/usr/bin/php"

remote() { ssh -p "$SSH_PORT" "$SSH_HOST" "$@"; }

kirim() {
    local folder="${1:-}" opsi="${2:-}"
    [ -d "$folder" ] || { echo "Folder tidak ada: $folder" >&2; exit 1; }
    local masuk="catatan-masuk-$(date +%Y%m%d%H%M%S)-$$"
    tar -C "$folder" -cf - . | remote "mkdir -p ~/$masuk && tar -xf - -C ~/$masuk && cd $APP_DIR && $PHP artisan perubahan:catat ~/$masuk --hapus $opsi"
}

case "${1:-}" in
    baru)
        slug="${2:?Sebutkan slug, misalnya 2027-01-02-masalah-wajib-pulang}"
        folder="${TMPDIR:-/tmp}/catatan/$slug"
        [ -e "$folder/catatan.md" ] && { echo "Sudah ada: $folder/catatan.md" >&2; exit 1; }
        mkdir -p "$folder"
        cat > "$folder/catatan.md" <<CONTOH
---
slug: $slug
judul: 
jenis: fitur
bagian: web
ref: web#0
versi: 
tanggal: $(date '+%Y-%m-%d %H:%M')
status: menunggu
sesi: 
---
## Ringkasan
Apa yang berubah dan gunanya, dua atau tiga kalimat untuk owner.

![Keterangan gambar](gambar.png)

## Cara pakai
- Buka menu ...

## Yang perlu diketahui
- Setelan bawaan, batasan, dan yang belum dicek.

## Log teknis
- PR, hasil tes, waktu deploy atau versi APK.
CONTOH
        command -v cygpath >/dev/null 2>&1 && folder="$(cygpath -m "$folder")"
        echo "$folder"
        ;;
    cek) kirim "${2:-}" --cek ;;
    simpan) kirim "${2:-}" ;;
    kurang) remote "cd $APP_DIR && $PHP artisan perubahan:kurang" ;;
    rilis)
        bagian="${2:?web atau mobile}"
        versi="$(printf '%s' "${3:-}" | tr -cd 'A-Za-z0-9._ -')"
        git log --first-parent -n 300 --format='%H%x1f%cI%x1f%s%x1f%b%x1e' HEAD \
            | remote "cd $APP_DIR && $PHP artisan perubahan:rilis $bagian --versi='$versi'"
        ;;
    *) sed -n '2,10p' "$0"; exit 1 ;;
esac
