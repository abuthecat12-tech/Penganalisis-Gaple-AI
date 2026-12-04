package com.abuthecat12.gapleai;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
public class AssistantOverlayService extends Service {
 private WindowManager wm; private TextView bubble; private WindowManager.LayoutParams lp;
 @Override public void onCreate(){super.onCreate();
  if(Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this)){stopSelf();return;}
  wm=(WindowManager)getSystemService(WINDOW_SERVICE);bubble=new TextView(this);bubble.setText("AI");bubble.setTextColor(0xffffffff);bubble.setTextSize(15);bubble.setGravity(Gravity.CENTER);bubble.setBackgroundColor(0xff176b49);bubble.setPadding(18,12,18,12);
  int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
  lp=new WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.RIGHT|Gravity.CENTER_VERTICAL;lp.x=12;
  bubble.setOnClickListener(v->{Intent i=new Intent(this,MainActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);startActivity(i);});
  bubble.setOnTouchListener(new android.view.View.OnTouchListener(){float sx,sy;int ox,oy;boolean moved;public boolean onTouch(android.view.View v,android.view.MotionEvent e){if(e.getAction()==0){sx=e.getRawX();sy=e.getRawY();ox=lp.x;oy=lp.y;moved=false;return true;}if(e.getAction()==2){float dx=e.getRawX()-sx,dy=e.getRawY()-sy;if(Math.abs(dx)>8||Math.abs(dy)>8)moved=true;lp.x=Math.max(0,ox-(int)dx);lp.y=oy+(int)dy;try{wm.updateViewLayout(bubble,lp);}catch(Exception ignored){}return true;}if(e.getAction()==1){if(!moved)bubble.performClick();return true;}return true;}});
  try{wm.addView(bubble,lp);}catch(Exception e){stopSelf();}
 }
 @Override public int onStartCommand(Intent i,int f,int id){return START_STICKY;}
 @Override public void onDestroy(){if(wm!=null&&bubble!=null)try{wm.removeView(bubble);}catch(Exception ignored){}super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}