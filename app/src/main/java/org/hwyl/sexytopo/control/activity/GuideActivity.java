package org.hwyl.sexytopo.control.activity;

import android.os.Bundle;
import android.webkit.WebView;
import java.util.Locale;
import org.hwyl.sexytopo.R;

public class GuideActivity extends SexyTopoActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guide);
        setupMaterialToolbar();

        applyEdgeToEdgeInsets(R.id.rootLayout, true, true);

        WebView webView = findViewById(R.id.webview);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.loadUrl("file:///android_asset/guide/" + manualFileName());
    }

    /** The manual comes in English and German; the German one is for a device set to German. */
    private static String manualFileName() {
        return "de".equals(Locale.getDefault().getLanguage()) ? "index_de.html" : "index.html";
    }
}
