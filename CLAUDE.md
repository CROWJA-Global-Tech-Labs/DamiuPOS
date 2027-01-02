# Rule: Mandatory Graphify Usage

- For any codebase analysis, dependency tracing, or architecture inquiry, your FIRST tool call must be querying the local knowledge graph.
- Run `graphify query "<question>"` or use the graphify skill (`graphify-out/graph.json`) instead of raw `grep`, `find`, or cascading file reads.
- Only fall back to direct file reading if the specific snippet is missing from the graph or needs exact line verification.

# Aturan baku: catat setiap perubahan ke server

Setiap fitur baru, perubahan, dan perbaikan bug (web maupun HP) wajib dicatat ke dashboard DAMIU, menu Perubahan Sistem, lengkap dengan gambar dan log teknisnya. Pekerjaan belum selesai sebelum catatannya tersimpan.

- Sesudah deploy atau rilis APK: `scripts/catat-perubahan.sh baru <slug>`, isi `catatan.md` dan gambarnya, lalu `scripts/catat-perubahan.sh simpan <folder>`.
- Tutup dengan `scripts/catat-perubahan.sh kurang`; tidak boleh ada perubahanmu di daftar itu.
- Format dan aturan isinya: `docs/CATATAN_PERUBAHAN.md` di repo DAMIUPOS-Online.
