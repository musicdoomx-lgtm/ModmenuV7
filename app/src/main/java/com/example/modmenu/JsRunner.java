package com.example.modmenu;

import android.content.Context;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

/**
 * Menjalankan JavaScript di WebView terisolasi (tanpa jaringan dan file).
 * Script hanya bisa memanggil tap, hold, swipe, sleep, dan log.
 */
final class JsRunner {

    interface Host {
        /** Memblokir sampai gesture selesai. false = script harus berhenti. */
        boolean gesture(int x1, int y1, int x2, int y2, int ms);
        boolean pause(int ms);
        void log(String message);
        void finished(String error);
    }

    private final WebView web;
    private final Host host;

    JsRunner(Context context, String source, Host host) {
        this.host = host;
        web = new WebView(context);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.addJavascriptInterface(new Bridge(), "bot");

        String code = "(function(){"
                + "function ok(v){if(!v)throw new Error('STOP');}"
                + "function tap(x,y){ok(bot.gesture(x,y,x,y,30));}"
                + "function hold(x,y,ms){ok(bot.gesture(x,y,x,y,ms));}"
                + "function swipe(a,b,c,d,ms){ok(bot.gesture(a,b,c,d,ms||300));}"
                + "function sleep(ms){ok(bot.pause(ms));}"
                + "function log(m){bot.log(String(m));}"
                + "try{new Function('tap','hold','swipe','sleep','log',"
                + JSONObject.quote(source)
                + ")(tap,hold,swipe,sleep,log);bot.finished('');}"
                + "catch(e){bot.finished(String(e));}"
                + "})();";

        web.setWebViewClient(new WebViewClient() {
            private boolean started;

            @Override
            public void onPageFinished(WebView view, String url) {
                if (started) return;
                started = true;
                view.evaluateJavascript(code, null);
            }
        });
        web.loadData("<html></html>", "text/html", "utf-8");
    }

    void destroy() {
        web.destroy();
    }

    private final class Bridge {
        @JavascriptInterface
        public boolean gesture(int x1, int y1, int x2, int y2, int ms) {
            return host.gesture(x1, y1, x2, y2, ms);
        }

        @JavascriptInterface
        public boolean pause(int ms) {
            return host.pause(ms);
        }

        @JavascriptInterface
        public void log(String message) {
            host.log(message);
        }

        @JavascriptInterface
        public void finished(String error) {
            host.finished(error);
        }
    }
}
