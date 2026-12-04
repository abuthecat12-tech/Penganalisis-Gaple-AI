package com.abuthecat12.gapleai;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class AssistantOverlayService extends Service {
 private WindowManager wm;
 private TextView bubble;
 private WindowManager.LayoutParams bubbleLp;
 private LinearLayout panel;
 private LinearLayout messages;
 private EditText input;
 private WindowManager.LayoutParams panelLp;
 private boolean panelOpen=false;

 @Override public void onCreate(){
  super.onCreate();
  if(Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this)){stopSelf();return;}
  wm=(WindowManager)getSystemService(WINDOW_SERVICE);
  bubble=new TextView(this);bubble.setText("AI");bubble.setTextColor(0xffffffff);bubble.setTextSize(15);bubble.setGravity(Gravity.CENTER);bubble.setBackground(round(0xff176b49,100));bubble.setPadding(18,12,18,12);
  int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
  bubbleLp=new WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);bubbleLp.gravity=Gravity.RIGHT|Gravity.CENTER_VERTICAL;bubbleLp.x=12;
  bubble.setOnClickListener(v->togglePanel());
  bubble.setOnTouchListener(new View.OnTouchListener(){float sx,sy;int ox,oy;boolean moved;public boolean onTouch(View v,android.view.MotionEvent e){if(e.getAction()==0){sx=e.getRawX();sy=e.getRawY();ox=bubbleLp.x;oy=bubbleLp.y;moved=false;return true;}if(e.getAction()==2){float dx=e.getRawX()-sx,dy=e.getRawY()-sy;if(Math.abs(dx)>8||Math.abs(dy)>8)moved=true;bubbleLp.x=Math.max(0,ox-(int)dx);bubbleLp.y=oy+(int)dy;try{wm.updateViewLayout(bubble,bubbleLp);}catch(Exception ignored){}return true;}if(e.getAction()==1){if(!moved)bubble.performClick();return true;}return true;}});
  try{wm.addView(bubble,bubbleLp);}catch(Exception e){stopSelf();}
 }
 private android.graphics.drawable.GradientDrawable round(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d;}
 private void togglePanel(){if(panelOpen){closePanel();return;}showPanel();}
 private void showPanel(){
  if(panelOpen)return;
  int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
  panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(14,12,14,12);panel.setBackground(round(0xfff7faf5,22));
  TextView head=new TextView(this);head.setText("Asisten Live Gaple     ×");head.setTextColor(0xff14291f);head.setTextSize(17);head.setPadding(4,4,4,12);head.setOnClickListener(v->closePanel());panel.addView(head);
  ScrollView scroll=new ScrollView(this);messages=new LinearLayout(this);messages.setOrientation(LinearLayout.VERTICAL);scroll.addView(messages);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,0,1);panel.addView(scroll,sp);
  addMessage("Asisten siap. Panel ini tampil di atas permainan. Tanyakan langkah berikutnya.",false);
  LinearLayout compose=new LinearLayout(this);compose.setOrientation(LinearLayout.HORIZONTAL);
  input=new EditText(this);input.setSingleLine(true);input.setTextSize(14);input.setHint("Tanya strategi…");compose.addView(input,new LinearLayout.LayoutParams(0,-2,1));
  Button send=new Button(this);send.setText("Kirim");compose.addView(send);send.setOnClickListener(v->sendMessage());
  panel.addView(compose);
  panelLp=new WindowManager.LayoutParams(-1,Math.min((int)(getResources().getDisplayMetrics().heightPixels*.62),720),type,WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
  panelLp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;panelLp.softInputMode=android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
  try{wm.addView(panel,panelLp);panelOpen=true;}catch(Exception e){panel=null;}
 }
 private void closePanel(){if(panel!=null)try{wm.removeView(panel);}catch(Exception ignored){}panel=null;panelOpen=false;}
 private void addMessage(String text,boolean user){if(messages==null)return;TextView t=new TextView(this);t.setText(text);t.setTextColor(0xff14291f);t.setTextSize(14);t.setPadding(10,8,10,8);t.setBackground(round(user?0xffdcefe3:0xffe8eee8,14));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,4,0,4);messages.addView(t,p);}
 private void sendMessage(){
  if(input==null)return;String msg=input.getText().toString().trim();if(msg.isEmpty())return;input.setText("");addMessage(msg,true);addMessage("Sedang berpikir…",false);
  new Thread(()->{HttpURLConnection c=null;String answer;try{
   URL u=new URL("http://127.0.0.1:8081/api/public/assistant");c=(HttpURLConnection)u.openConnection();c.setRequestMethod("POST");c.setConnectTimeout(10000);c.setReadTimeout(60000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");
   JSONObject body=new JSONObject().put("message",msg).put("context",new JSONObject(MainActivity.getAssistantContext()));
   try(OutputStream os=c.getOutputStream()){os.write(body.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
   int status=c.getResponseCode();java.io.InputStream is=status>=200&&status<300?c.getInputStream():c.getErrorStream();StringBuilder out=new StringBuilder();try(BufferedReader r=new BufferedReader(new InputStreamReader(is,java.nio.charset.StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)out.append(line);}
   JSONObject result=new JSONObject(out.toString());if(status<200||status>=300)throw new Exception(result.optString("error","Server AI gagal."));answer=result.optString("answer","AI belum memberi jawaban.");
  }catch(Exception e){answer="Belum bisa menjawab: "+e.getMessage();}finally{if(c!=null)c.disconnect();}
   final String reply=answer;new android.os.Handler(getMainLooper()).post(()->addMessage(reply,false));
  }).start();
 }
 @Override public int onStartCommand(Intent i,int f,int id){return START_STICKY;}
 @Override public void onDestroy(){closePanel();if(wm!=null&&bubble!=null)try{wm.removeView(bubble);}catch(Exception ignored){}super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}