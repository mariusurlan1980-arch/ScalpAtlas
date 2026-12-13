package com.scalpatlas.v2;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
public class MainActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b); WebView w=new WebView(this); w.getSettings().setJavaScriptEnabled(true); w.getSettings().setAllowFileAccessFromFileURLs(true); setContentView(w); w.loadUrl("file:///android_asset/index.html");}
}
