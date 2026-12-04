package com.abuthecat12.gapleai;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.webkit.*;
import android.widget.Toast;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;

public class MainActivity extends Activity {
    private static final int FILE_CHOOSER=41, WEB_PERMISSION=42, SCREEN_PERMISSION=43, VOICE_PERMISSION=44;
    private static volatile MainActivity instance;
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingWebPermission;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean listening=false;
    private boolean screenCaptureRequested=false;
    private static volatile String assistantContextJson="{}";
    public static String getAssistantContext(){return assistantContextJson;}

    public static void sendScreenFrame(String base64){MainActivity a=instance;if(a!=null)a.runOnUiThread(()->{if(a.webView!=null)a.webView.evaluateJavascript("window.onNativeScreenFrame && window.onNativeScreenFrame('"+base64+"')",null);});}
    public static void notifyScreenState(boolean active){MainActivity a=instance;if(a!=null)a.runOnUiThread(()->{a.screenCaptureRequested=active;if(a.webView!=null)a.webView.evaluateJavascript("window.onNativeScreenState && window.onNativeScreenState("+active+")",null);});}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);instance=this;
        tts=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS)tts.setLanguage(new Locale("id","ID"));});
        webView=new WebView(this);setContentView(webView);
        WebSettings settings=webView.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setMediaPlaybackRequiresUserGesture(false);settings.setAllowFileAccess(true);settings.setAllowContentAccess(true);
        webView.addJavascriptInterface(new NativeBridge(),"AndroidBridge");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest request){runOnUiThread(()->{
                pendingWebPermission=request;boolean audio=false,video=false;
                for(String r:request.getResources()){if(PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r))audio=true;if(PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r))video=true;}
                ArrayList<String> ask=new ArrayList<>();if(audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)ask.add(Manifest.permission.RECORD_AUDIO);if(video&&checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)ask.add(Manifest.permission.CAMERA);
                if(ask.isEmpty())request.grant(request.getResources());else requestPermissions(ask.toArray(new String[0]),WEB_PERMISSION);
            });}
            @Override public void onPermissionRequestCanceled(PermissionRequest r){if(pendingWebPermission==r)pendingWebPermission=null;}
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){if(fileCallback!=null)fileCallback.onReceiveValue(null);fileCallback=cb;try{startActivityForResult(p.createIntent(),FILE_CHOOSER);}catch(Exception e){fileCallback=null;cb.onReceiveValue(null);}return true;}
        });
        if(state==null)webView.loadUrl("file:///android_asset/index.html");else webView.restoreState(state);
    }
    private class NativeBridge {
        @JavascriptInterface public void setAssistantContext(String json){if(json!=null&&json.length()<10000)assistantContextJson=json;}
        @JavascriptInterface public void startScreenCapture(){runOnUiThread(()->{MediaProjectionManager m=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);startActivityForResult(m.createScreenCaptureIntent(),SCREEN_PERMISSION);});}
        @JavascriptInterface public void stopScreenCapture(){runOnUiThread(()->stopService(new Intent(MainActivity.this,ScreenCaptureService.class).setAction(ScreenCaptureService.ACTION_STOP)));}
        @JavascriptInterface public void speak(String text){runOnUiThread(()->{if(tts!=null){tts.stop();tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"gaple-tts");}});}
        @JavascriptInterface public void analyzeFrame(String base64){
            new Thread(()->{
                HttpURLConnection conn=null;
                try{
                    URL url=new URL("http://127.0.0.1:8081/api/public/screen");
                    conn=(HttpURLConnection)url.openConnection();conn.setRequestMethod("POST");conn.setConnectTimeout(12000);conn.setReadTimeout(60000);conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/json; charset=utf-8");
                    String body=new JSONObject().put("image","data:image/jpeg;base64,"+base64).toString();
                    try(OutputStream os=conn.getOutputStream()){os.write(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
                    int status=conn.getResponseCode();java.io.InputStream stream=status>=200&&status<300?conn.getInputStream():conn.getErrorStream();
                    StringBuilder out=new StringBuilder();try(BufferedReader br=new BufferedReader(new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8))){String line;while((line=br.readLine())!=null)out.append(line);}
                    String payload=out.toString();runOnUiThread(()->js("window.onNativeAnalysisResult && window.onNativeAnalysisResult("+JSONObject.quote(payload)+")"));
                }catch(Exception e){String msg=e.getMessage()==null?"Backend lokal tidak aktif":e.getMessage();runOnUiThread(()->js("window.onNativeAnalysisError && window.onNativeAnalysisError("+JSONObject.quote(msg)+")"));}
                finally{if(conn!=null)conn.disconnect();}
            }).start();
        }
        @JavascriptInterface public void startVoice(){runOnUiThread(()->beginVoice());}
        @JavascriptInterface public void stopVoice(){runOnUiThread(()->{listening=false;if(recognizer!=null)recognizer.stopListening();});}
    }
    private void beginVoice(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},VOICE_PERMISSION);return;}
        if(!SpeechRecognizer.isRecognitionAvailable(this)){js("window.onNativeVoiceError && window.onNativeVoiceError('Pengenalan suara tidak tersedia di perangkat ini.')");return;}
        if(recognizer!=null)recognizer.destroy();recognizer=SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener(){
            public void onReadyForSpeech(Bundle b){listening=true;js("window.onNativeVoiceState && window.onNativeVoiceState(true)");}
            public void onBeginningOfSpeech(){} public void onRmsChanged(float r){} public void onBufferReceived(byte[] b){}
            public void onEndOfSpeech(){}
            public void onError(int e){if(listening&&e!=SpeechRecognizer.ERROR_CLIENT){restartVoice();}else js("window.onNativeVoiceState && window.onNativeVoiceState(false)");}
            public void onResults(Bundle b){deliver(b);if(listening)restartVoice();}
            public void onPartialResults(Bundle b){}
            public void onEvent(int e,Bundle b){}
        });restartVoice();
    }
    private void restartVoice(){if(!listening&&recognizer==null)return;try{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"id-ID");i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);recognizer.startListening(i);}catch(Exception e){js("window.onNativeVoiceError && window.onNativeVoiceError('Gagal memulai mikrofon.')");}}
    private void deliver(Bundle b){if(b==null)return;ArrayList<String> x=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(x!=null&&!x.isEmpty()){String q=x.get(0).replace("\\","\\\\").replace("'","\\'").replace("\n"," ");js("window.onNativeVoiceText && window.onNativeVoiceText('"+q+"')");}}
    private void js(String s){if(webView!=null)webView.evaluateJavascript(s,null);}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] r){super.onRequestPermissionsResult(code,p,r);
        if(code==WEB_PERMISSION&&pendingWebPermission!=null){boolean ok=true;for(int x:r)if(x!=PackageManager.PERMISSION_GRANTED)ok=false;if(ok)pendingWebPermission.grant(pendingWebPermission.getResources());else pendingWebPermission.deny();pendingWebPermission=null;}
        if(code==VOICE_PERMISSION&&r.length>0&&r[0]==PackageManager.PERMISSION_GRANTED)beginVoice();else if(code==VOICE_PERMISSION)js("window.onNativeVoiceError && window.onNativeVoiceError('Izin mikrofon ditolak.')");
    }
    @Override protected void onActivityResult(int code,int result,Intent data){super.onActivityResult(code,result,data);
        if(code==FILE_CHOOSER&&fileCallback!=null){fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,data));fileCallback=null;}
        if(code==SCREEN_PERMISSION){if(result==RESULT_OK&&data!=null){screenCaptureRequested=true;Intent s=new Intent(this,ScreenCaptureService.class).setAction(ScreenCaptureService.ACTION_START).putExtra(ScreenCaptureService.EXTRA_RESULT,result).putExtra(ScreenCaptureService.EXTRA_DATA,data);if(Build.VERSION.SDK_INT>=26)startForegroundService(s);else startService(s);if(Build.VERSION.SDK_INT>=23&&!android.provider.Settings.canDrawOverlays(this)){Intent overlay=new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()));startActivity(overlay);}else startService(new Intent(this,AssistantOverlayService.class));}else js("window.onNativeScreenError && window.onNativeScreenError('Izin berbagi layar dibatalkan.')");}
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);if(webView!=null)webView.postDelayed(()->js("if(window.openAssistantPanel)window.openAssistantPanel();"),350);}
    @Override protected void onResume(){super.onResume();if(screenCaptureRequested&&Build.VERSION.SDK_INT>=23&&android.provider.Settings.canDrawOverlays(this))startService(new Intent(this,AssistantOverlayService.class));}
    @Override protected void onSaveInstanceState(Bundle out){webView.saveState(out);super.onSaveInstanceState(out);}
    @Override public void onBackPressed(){if(webView!=null&&webView.canGoBack())webView.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){instance=null;if(recognizer!=null)recognizer.destroy();if(tts!=null){tts.stop();tts.shutdown();}if(fileCallback!=null)fileCallback.onReceiveValue(null);if(webView!=null){webView.destroy();webView=null;}super.onDestroy();}
}