package com.htc.calendarwidget;
import android.app.PendingIntent; import android.appwidget.*; import android.content.*; import android.graphics.*; import android.net.Uri; import android.widget.RemoteViews; import java.text.SimpleDateFormat; import java.util.*;
public class CalendarWidgetProvider extends AppWidgetProvider {
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids) update(c,m,id);}
 public void onReceive(Context c,Intent i){super.onReceive(c,i); if(Intent.ACTION_DATE_CHANGED.equals(i.getAction())||Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())){AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:m.getAppWidgetIds(new ComponentName(c,CalendarWidgetProvider.class)))update(c,m,id);}}
 private void update(Context c,AppWidgetManager m,int id){
  Bitmap b=draw(Calendar.getInstance()); RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_placeholder);v.setImageViewBitmap(R.id.calendar_image,b);
  Intent in=new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+System.currentTimeMillis()));in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  PendingIntent pi=PendingIntent.getActivity(c,id,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);v.setOnClickPendingIntent(R.id.calendar_image,pi);m.updateAppWidget(id,v);b.recycle();
 }
 private Bitmap draw(Calendar now){
  int w=513,h=761; Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(3);
  p.setShader(new LinearGradient(0,0,0,h,0xFF111820,0xFF26384A,Shader.TileMode.CLAMP));c.drawRoundRect(3,18,510,754,18,18,p);p.setShader(null);
  p.setColor(0xAA080B10);c.drawRoundRect(5,26,508,744,12,12,p);
  p.setColor(0xFF34383D);c.drawRect(5,27,508,91,p);p.setColor(0xFF080A0D);c.drawRect(5,92,508,121,p);
  p.setColor(Color.WHITE);p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(40);
  String mon=new SimpleDateFormat("MMM yyyy 'г.'",new Locale("ru")).format(now.getTime());c.drawText(mon,120,72,p);
  p.setTextAlign(Paint.Align.CENTER);p.setTextSize(22);String[] wd={"ВС","ПН","ВТ","СР","ЧТ","ПТ","СБ"};for(int x=0;x<7;x++)c.drawText(wd[x],41+x*72.8f,114,p);
  p.setColor(0x557A8EA3);for(int r=0;r<6;r++)for(int x=0;x<7;x++)c.drawRect(5+x*72.8f,122+r*103.5f,5+(x+1)*72.8f,122+(r+1)*103.5f,p);
  p.setColor(0x663A4149);p.setStrokeWidth(1.4f);for(int x=1;x<7;x++)c.drawLine(5+x*72.8f,122,5+x*72.8f,743,p);for(int r=1;r<6;r++)c.drawLine(5,122+r*103.5f,508,122+r*103.5f,p);
  Calendar d=(Calendar)now.clone();d.set(Calendar.DAY_OF_MONTH,1);int off=d.get(Calendar.DAY_OF_WEEK)-1;d.add(Calendar.DAY_OF_MONTH,-off);
  p.setTextSize(42);p.setTypeface(Typeface.create("sans-serif",0));p.setTextAlign(Paint.Align.CENTER);
  for(int k=0;k<42;k++){int col=k%7,row=k/7;float x=41+col*72.8f,y=183+row*103.5f;boolean same=d.get(Calendar.MONTH)==now.get(Calendar.MONTH);
   if(d.get(Calendar.YEAR)==now.get(Calendar.YEAR)&&d.get(Calendar.DAY_OF_YEAR)==now.get(Calendar.DAY_OF_YEAR)){p.setShader(new LinearGradient(x-31,y-42,x+31,y+42,0xFF777777,0xFF050505,Shader.TileMode.CLAMP));c.drawRoundRect(x-31,y-42,x+31,y+42,9,9,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0xFF9C9C9C);c.drawRoundRect(x-31,y-42,x+31,y+42,9,9,p);p.setStyle(Paint.Style.FILL);}
   p.setColor(same?Color.WHITE:0xFFB0B5BB);c.drawText(""+d.get(Calendar.DAY_OF_MONTH),x,y+14,p);d.add(Calendar.DAY_OF_MONTH,1);
  }
  // HTC-style red tear-off date page in the upper-left corner
  p.setColor(0xFFB51F24);Path page=new Path();page.moveTo(35,16);page.lineTo(110,28);page.lineTo(92,105);page.lineTo(12,85);page.close();c.drawPath(page,p);
  p.setColor(Color.WHITE);p.setTextSize(17);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);c.drawText(new SimpleDateFormat("MMM",new Locale("ru")).format(now.getTime()).toUpperCase(new Locale("ru")),57,42,p);
  p.setColor(0xFFF5F5F5);c.drawRoundRect(14,43,100,129,5,5,p);p.setColor(Color.BLACK);p.setTextSize(47);c.drawText(""+now.get(Calendar.DAY_OF_MONTH),58,105,p);
  p.setTextAlign(Paint.Align.LEFT);return b;
 }
}