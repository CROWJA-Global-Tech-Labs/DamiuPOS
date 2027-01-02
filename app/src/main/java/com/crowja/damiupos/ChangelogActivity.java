package com.crowja.damiupos;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.crowja.damiupos.util.MiniMarkdown;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;

/**
 * Menampilkan Changelog &amp; daftar fitur aplikasi. Konten dibaca dari
 * {@code res/raw/changelog.md} lalu dirender dengan styling Markdown ringan
 * (heading, sub-heading, bullet, **tebal**).
 */
public class ChangelogActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_changelog);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        TextView tv = findViewById(R.id.tvChangelog);
        tv.setText(MiniMarkdown.render(this, readRaw()));
    }

    private String readRaw() {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = getResources().openRawResource(R.raw.changelog);
             BufferedReader br = new BufferedReader(
                     new InputStreamReader(is, Charset.forName("UTF-8")))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception e) {
            return "Changelog tidak tersedia.";
        }
        return sb.toString();
    }
}
