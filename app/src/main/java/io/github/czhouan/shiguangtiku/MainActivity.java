package io.github.czhouan.shiguangtiku;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.webkit.WebViewAssetLoader;

import java.io.OutputStream;

/**
 * 拾光题库 · 极简 WebView 壳（纯离线）。
 *
 * - 通过 WebViewAssetLoader 以 https://appassets.androidplatform.net 安全上下文
 *   加载内嵌的 拾光题库.html（IndexedDB 在安全上下文下才可靠可用）。
 * - 不申请相机权限；导入资料走 <input type=file> → 系统文件选择器。
 * - 导出/下载：拦截页面内 blob: 下载链接，JS 桥分块传字节，
 *   写入公共「下载」目录（MediaStore，Android 10+，无需存储权限）。
 * - 不申请 INTERNET 权限：任何数据都不出手机。
 */
public class MainActivity extends Activity {

    private static final int REQ_FILE = 1;
    private static final String PAGE_URL =
            "https://appassets.androidplatform.net/assets/shiguang-tiku.html";

    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);

        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain("appassets.androidplatform.net")
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                // 注入 blob: 下载链接拦截脚本（导出题库/记录用）
                view.evaluateJavascript(
                        "(function(){" +
                        "if(window.__sgDlShim)return;window.__sgDlShim=1;" +
                        "document.addEventListener('click',function(e){" +
                        " var t=e.target&&e.target.closest?e.target.closest('a[href^=\"blob:\"]'):null;" +
                        " if(!t)return;" +
                        " var n=t.getAttribute('download')||'export.bin';" +
                        " e.preventDefault();e.stopPropagation();" +
                        " fetch(t.href).then(function(r){return r.blob();}).then(function(b){" +
                        "  var fr=new FileReader();" +
                        "  fr.onload=function(){" +
                        "   var d=fr.result;if(d&&d.indexOf('base64,')>=0){" +
                        "    window.ShiGuangNative.saveFile(n,d.substring(d.indexOf('base64,')+7));" +
                        "   }" +
                        "  };" +
                        "  fr.readAsDataURL(b);" +
                        " });" +
                        "},true);" +
                        "})();", null);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(Intent.createChooser(intent, "选择要导入的资料"), REQ_FILE);
                return true;
            }
        });

        webView.addJavascriptInterface(new NativeBridge(), "ShiGuangNative");

        Toast.makeText(this, "拾光题库 v1.4.0 (5)", Toast.LENGTH_SHORT).show();
        webView.loadUrl(PAGE_URL);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE && fileCallback != null) {
            Uri uri = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                uri = data.getData();
            }
            fileCallback.onReceiveValue(uri != null ? new Uri[]{uri} : null);
            fileCallback = null;
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }

    /**
     * JS 桥：saveFile(name, base64) 把页面导出的内容写入公共「下载」目录。
     * base64 为整段 DataURL 去头后的载荷。
     */
    private class NativeBridge {
        @JavascriptInterface
        public String saveFile(String rawName, String b64) {
            final String name = sanitize(rawName);
            if (name == null || b64 == null || b64.isEmpty()) return "ERR 参数无效";
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = getContentResolver()
                        .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return "ERR 无法创建下载条目";
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) return "ERR 无法打开输出流";
                    os.write(data);
                    os.flush();
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
                runOnUiThread(() -> Toast.makeText(MainActivity.this,
                        "已保存到「下载/" + name + "」", Toast.LENGTH_SHORT).show());
                return "OK 已保存到「下载/" + name + "」";
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        private String sanitize(String name) {
            if (name == null) return null;
            String cleaned = name.replaceAll("[\\\\/:*?\"<>|\\x00-\\x1f]", "-").trim();
            if (cleaned.isEmpty()) cleaned = "shiguang-export.bin";
            return cleaned;
        }
    }
}
