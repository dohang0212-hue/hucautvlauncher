package com.hucau.tv;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    // Trang web nằm trong app (assets/www) nhưng được phục vụ qua địa chỉ https ảo này
    private static final String HOST = "appassets.androidplatform.net";
    private static final String HOME = "https://" + HOST + "/www/index.html";
    private static final int REQUEST_VOICE = 1;

    private FrameLayout root;
    private WebView web;
    private View fullView;
    private WebChromeClient.CustomViewCallback fullCallback;
    private WebChromeClient chrome;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setTextZoom(100);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);

        web.setBackgroundColor(0xFF070916);
        web.addJavascriptInterface(new Bridge(), "AndroidTV");
        web.setWebViewClient(new Client());
        chrome = new Chrome();
        web.setWebChromeClient(chrome);
        web.loadUrl(HOME);
        web.requestFocus();
    }

    private class Client extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            if (!HOST.equals(u.getHost())) return null;
            String path = u.getPath() == null ? "" : u.getPath();
            try {
                if (path.startsWith("/www/")) {
                    InputStream in = getAssets().open(path.substring(1));
                    return new WebResourceResponse(mime(path), path.endsWith(".html") ? "utf-8" : null, in);
                }
                if (path.startsWith("/icon/")) {
                    return new WebResourceResponse("image/png", null, banner(u.getLastPathSegment()));
                }
            } catch (IOException | PackageManager.NameNotFoundException e) {
                // Không tìm thấy: trả về phản hồi rỗng bên dưới
            }
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                    null, new ByteArrayInputStream(new byte[0]));
        }

        // Chỉ trang của app được mở trong WebView; link ngoài mở bằng ứng dụng khác
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) return false;
            open(new Intent(Intent.ACTION_VIEW, u));
            return true;
        }
    }

    private class Chrome extends WebChromeClient {
        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (fullView != null) {
                callback.onCustomViewHidden();
                return;
            }
            fullView = view;
            fullCallback = callback;
            root.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            web.setVisibility(View.INVISIBLE);
            view.setFocusable(true);
            view.requestFocus();
        }

        @Override
        public void onHideCustomView() {
            if (fullView == null) return;
            root.removeView(fullView);
            fullView = null;
            web.setVisibility(View.VISIBLE);
            web.requestFocus();
            fullCallback.onCustomViewHidden();
            fullCallback = null;
        }
    }

    // Các hàm trang web gọi qua window.AndroidTV
    private class Bridge {
        @JavascriptInterface
        public String getApps() {
            PackageManager pm = getPackageManager();
            Map<String, String> found = new LinkedHashMap<>();
            String[] categories = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
            for (String category : categories) {
                Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
                for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
                    String pkg = r.activityInfo.packageName;
                    if (!pkg.equals(getPackageName()) && !found.containsKey(pkg)) {
                        found.put(pkg, String.valueOf(r.activityInfo.applicationInfo.loadLabel(pm)));
                    }
                }
            }
            List<Map.Entry<String, String>> list = new ArrayList<>(found.entrySet());
            final Collator collator = Collator.getInstance(new Locale("vi", "VN"));
            Collections.sort(list, new Comparator<Map.Entry<String, String>>() {
                @Override
                public int compare(Map.Entry<String, String> a, Map.Entry<String, String> b) {
                    return collator.compare(a.getValue(), b.getValue());
                }
            });
            JSONArray out = new JSONArray();
            try {
                for (Map.Entry<String, String> app : list) {
                    out.put(new JSONObject().put("id", app.getKey()).put("name", app.getValue()));
                }
            } catch (JSONException e) {
                return "[]";
            }
            return out.toString();
        }

        @JavascriptInterface
        public void launch(final String pkg) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    PackageManager pm = getPackageManager();
                    Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
                    if (i == null) i = pm.getLaunchIntentForPackage(pkg);
                    if (i != null) open(i);
                }
            });
        }

        @JavascriptInterface
        public void openSettings() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    open(new Intent(Settings.ACTION_SETTINGS));
                }
            });
        }

        @JavascriptInterface
        public void chooseHome() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                    } catch (RuntimeException e) {
                        // Một số TV box không có trang chọn màn hình chính: mở Cài đặt chung
                        open(new Intent(Settings.ACTION_SETTINGS));
                    }
                }
            });
        }

        @JavascriptInterface
        public void voice(final String language) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
                    try {
                        startActivityForResult(i, REQUEST_VOICE);
                    } catch (RuntimeException e) {
                        js("window.hcVoice && hcVoice(null)");
                    }
                }
            });
        }

        @JavascriptInterface
        public void awake(final boolean on) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
        }
    }

    // Hình 16:9 của ứng dụng: dùng banner Android TV nếu có, không thì đặt biểu tượng giữa nền màu
    private InputStream banner(String pkg) throws PackageManager.NameNotFoundException {
        PackageManager pm = getPackageManager();
        Drawable banner = null;
        Intent tv = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (tv != null) banner = pm.getActivityBanner(tv);
        if (banner == null) banner = pm.getApplicationBanner(pkg);
        Bitmap bitmap = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        if (banner != null) {
            banner.setBounds(0, 0, 320, 180);
            banner.draw(canvas);
        } else {
            canvas.drawColor(0xFF232A4A);
            Drawable icon = pm.getApplicationIcon(pkg);
            icon.setBounds(100, 30, 220, 150);
            icon.draw(canvas);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        return new ByteArrayInputStream(out.toByteArray());
    }

    // App này có đang là màn hình chính mặc định không
    private boolean isHomeApp() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo r = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.hasCategory(Intent.CATEGORY_HOME)) js("window.hcHome && hcHome()");
    }

    private static String mime(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".js")) return "text/javascript";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".mp4")) return "video/mp4";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".webp")) return "image/webp";
        return "application/octet-stream";
    }

    private void open(Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            // Thiết bị không có ứng dụng nào mở được yêu cầu này
        }
    }

    private void js(String code) {
        web.evaluateJavascript(code, null);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQUEST_VOICE || result != RESULT_OK || data == null) return;
        List<String> words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (words != null && !words.isEmpty()) {
            js("window.hcVoice && hcVoice(" + JSONObject.quote(words.get(0)) + ")");
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (fullView != null) {
            js("document.fullscreenElement && document.exitFullscreen()");
            chrome.onHideCustomView();
            return;
        }
        web.evaluateJavascript("window.hcBack ? hcBack() : false", value -> {
            // Là màn hình chính thì nút Back không thoát app
            if (!"true".equals(value) && !isHomeApp()) finish();
        });
    }

    @Override
    protected void onPause() {
        js("Array.prototype.forEach.call(document.querySelectorAll('video'), function (v) { v.pause(); })");
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        js("window.hcReloadApps && hcReloadApps()");
    }

    @Override
    protected void onDestroy() {
        root.removeAllViews();
        web.destroy();
        super.onDestroy();
    }
}
