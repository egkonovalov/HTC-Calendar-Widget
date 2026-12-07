package com.htc.calendarwidget;
import android.app.PendingIntent; import android.appwidget.AppWidgetManager; import android.appwidget.AppWidgetProvider; import android.content.*; import android.graphics.*; import android.net.Uri; import android.widget.RemoteViews; import android.view.Gravity; import java.util.Calendar;
public class CalendarWidgetProvider extends AppWidgetProvider {
 private static final int W=513,H=761;
 private static final String ACT_PREV="com.htc.calendarwidget.PREV", ACT_NEXT="com.htc.calendarwidget.NEXT";
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids){android.content.SharedPreferences sp=c.getSharedPreferences("calendar",0);String key="offset_"+id;if(!sp.contains(key))sp.edit().putInt(key,0).apply();update(c,m,id);}}
 @Override public void onReceive(Context c,Intent i){
  super.onReceive(c,i); String a=i.getAction();
  if(ACT_PREV.equals(a)||ACT_NEXT.equals(a)){
   int id=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
   if(id!=AppWidgetManager.INVALID_APPWIDGET_ID){android.content.SharedPreferences sp=c.getSharedPreferences("calendar",0);String key="offset_"+id;int off=sp.getInt(key,0)+(ACT_NEXT.equals(a)?1:-1);sp.edit().putInt(key,off).apply();update(c,AppWidgetManager.getInstance(c),id);} return;
  }
  if(Intent.ACTION_DATE_CHANGED.equals(a)||Intent.ACTION_TIMEZONE_CHANGED.equals(a)){AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:m.getAppWidgetIds(new ComponentName(c,CalendarWidgetProvider.class))){c.getSharedPreferences("calendar",0).edit().putInt("offset_"+id,0).apply();update(c,m,id);}}
 }
 private void update(Context c,AppWidgetManager m,int id){
  Calendar real=Calendar.getInstance(), shown=(Calendar)real.clone();shown.set(Calendar.DAY_OF_MONTH,1);shown.add(Calendar.MONTH,c.getSharedPreferences("calendar",0).getInt("offset_"+id,0));
  Bitmap b=draw(shown,real);RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_placeholder);v.setImageViewBitmap(R.id.calendar_image,b);
  Intent prev=new Intent(c,CalendarWidgetProvider.class).setAction(ACT_PREV).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
  Intent next=new Intent(c,CalendarWidgetProvider.class).setAction(ACT_NEXT).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
  v.setOnClickPendingIntent(R.id.nav_prev,PendingIntent.getBroadcast(c,id*2+1,prev,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  v.setOnClickPendingIntent(R.id.nav_next,PendingIntent.getBroadcast(c,id*2+2,next,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  Intent in=new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+System.currentTimeMillis()));in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  v.setOnClickPendingIntent(R.id.calendar_image,PendingIntent.getActivity(c,id,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  m.updateAppWidget(id,v);b.recycle();
 }
 private void header(Canvas c,Paint p,Calendar now){
  p.setShader(new LinearGradient(0,28,0,105,new int[]{0xFF85898C,0xFF45494D,0xFF171A1E,0xFF292D32},null,Shader.TileMode.CLAMP));c.drawRoundRect(4,28,509,128,17,17,p);p.setShader(null);
  p.setColor(0xFF090B0E);c.drawRect(4,102,509,128,p);p.setColor(0x667F858A);p.setStrokeWidth(1.2f);c.drawLine(5,29,508,29,p);
  String[] months={"янв.","февр.","мар.","апр.","мая","июня","июля","авг.","сент.","окт.","нояб.","дек."};
  p.setColor(Color.WHITE);p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(30);p.setTextAlign(Paint.Align.LEFT);p.setShadowLayer(2,0,1,0xCC000000);c.drawText(months[now.get(Calendar.MONTH)]+" "+now.get(Calendar.YEAR)+" г.",124,80,p);p.clearShadowLayer();
  p.setColor(0xFF74777B);p.setStrokeWidth(1.2f);c.drawLine(438,30,438,101,p);p.setColor(0xFFE7E9EB);p.setStrokeWidth(5.5f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
  Path a=new Path();a.moveTo(468,59);a.lineTo(485,76);a.lineTo(468,93);c.drawPath(a,p);p.setStrokeCap(Paint.Cap.BUTT);
  p.setColor(0xF5000000);c.drawRect(4,102,509,128,p);p.setColor(0xFF4A4D51);p.setStrokeWidth(1);c.drawLine(4,102,509,102,p);c.drawLine(4,127,509,127,p);
  String[] days={"ВС","ПН","ВТ","СР","ЧТ","ПТ","СБ"};p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(21);p.setColor(0xFFE8E9EB);for(int i=0;i<7;i++)c.drawText(days[i],40.5f+i*72.8f,121,p);
 }
 private Bitmap draw(Calendar now,Calendar real){Bitmap b=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  p.setShader(new LinearGradient(0,28,0,750,0x9910151B,0x85131B24,Shader.TileMode.CLAMP));c.drawRoundRect(3,28,510,750,17,17,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);p.setShader(new LinearGradient(0,28,0,750,0xFF777D83,0xFF111820,Shader.TileMode.CLAMP));c.drawRoundRect(3,28,510,750,17,17,p);p.setShader(null);p.setStyle(Paint.Style.FILL);header(c,p,now);
  // Dark smoked-glass surface, with the wallpaper softly visible beneath it.
  p.setShader(new LinearGradient(0,155,0,738,new int[]{0x0CFFFFFF,0x02FFFFFF,0x0A91B9D8},null,Shader.TileMode.CLAMP));c.drawRoundRect(5,156,508,738,2,2,p);p.setShader(null);
  float top=128,rowH=97.5f,left=4,colW=72.14f;
  p.setStyle(Paint.Style.FILL);
  p.setShader(new LinearGradient(0,top,0,top+rowH*6,new int[]{0x0B8CA9C0,0x050A1724,0x0A172B3D},null,Shader.TileMode.CLAMP));
  c.drawRect(left,top,509,top+rowH*6,p);p.setShader(null);
  // Very restrained alternating panes; the reference has almost uniform glass.
  for(int r=0;r<6;r++){
   p.setColor((r%2==0)?0x047E9CB8:0x060A1724);
   c.drawRect(left,top+r*rowH,509,top+(r+1)*rowH,p);
  }
  // Fine grey-blue cell borders, never heavy black bars.
  p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.BUTT);
  p.setColor(0x665E6B77);p.setStrokeWidth(1.15f);
  for(int col=1;col<7;col++){float x=left+col*colW;c.drawLine(x,top,x,top+rowH*6,p);}
  for(int r=1;r<6;r++){float y=top+r*rowH;c.drawLine(left,y,509,y,p);}
  p.setColor(0x285F7F96);p.setStrokeWidth(0.7f);
  for(int col=1;col<7;col++){float x=left+col*colW+1;c.drawLine(x,top+1,x,top+rowH*6-1,p);}
  for(int r=1;r<6;r++){float y=top+r*rowH+1;c.drawLine(left+1,y,508,y,p);}
  p.setColor(0x77545F69);p.setStrokeWidth(1.2f);c.drawRect(left,top,509,top+rowH*6,p);
  p.setStyle(Paint.Style.FILL);
  Calendar first=(Calendar)now.clone();first.set(Calendar.DAY_OF_MONTH,1);first.add(Calendar.DAY_OF_MONTH,-(first.get(Calendar.DAY_OF_WEEK)-Calendar.SUNDAY));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(40);p.setTypeface(Typeface.create("sans-serif",0));
  for(int k=0;k<42;k++){Calendar d=(Calendar)first.clone();d.add(Calendar.DAY_OF_MONTH,k);int col=k%7,row=k/7;float x=40.5f+col*72.8f,y=top+row*rowH+rowH*.36f;boolean in=d.get(Calendar.MONTH)==now.get(Calendar.MONTH);boolean today=d.get(Calendar.YEAR)==real.get(Calendar.YEAR)&&d.get(Calendar.DAY_OF_YEAR)==real.get(Calendar.DAY_OF_YEAR);if(today)today(c,x,y,p);p.setColor(in?0xFFF1F2F3:0xFFAEB3B9);c.drawText(Integer.toString(d.get(Calendar.DAY_OF_MONTH)),x,y+13,p);}
  tear(c,real,p);p.setShader(new LinearGradient(0,738,0,752,new int[]{0xFF343A40,0xFF747A80,0xFF151A20},null,Shader.TileMode.CLAMP));c.drawRoundRect(4,738,509,751,7,7,p);p.setShader(null);p.setColor(0xAA090C10);c.drawRoundRect(7,746,506,754,5,5,p);return b;
 }
 private void today(Canvas c,float x,float y,Paint p){RectF r=new RectF(x-32,y-47,x+32,y+47);p.setShader(new LinearGradient(r.left,r.top,r.left,r.bottom,new int[]{0xFF858585,0xFF454545,0xFF050505},null,Shader.TileMode.CLAMP));c.drawRoundRect(r,9,9,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.1f);p.setColor(0xFF9A9A9A);c.drawRoundRect(r,9,9,p);p.setStrokeWidth(1);p.setColor(0xFF25282B);c.drawRoundRect(r.left+3,r.top+3,r.right-3,r.bottom-3,7,7,p);p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,r.top,0,r.top+17,0x66FFFFFF,0x00FFFFFF,Shader.TileMode.CLAMP));c.drawRoundRect(r.left+4,r.top+3,r.right-4,r.top+23,6,6,p);p.setShader(null);}
 private void tear(Canvas c,Calendar now,Paint p){
  c.save();
  c.rotate(12,52,53);

  // Two exposed metal binder loops, with dark inner edges and bright steel highlights.
  p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
  p.setStrokeWidth(4.2f);p.setColor(0xFF17191B);
  c.drawArc(25,-13,43,31,180,180,false,p);
  c.drawArc(77,-13,95,31,180,180,false,p);
  p.setStrokeWidth(2.1f);p.setColor(0xFFB9C0C5);
  c.drawArc(27,-12,41,29,184,172,false,p);
  c.drawArc(79,-12,93,29,184,172,false,p);
  p.setStrokeWidth(1.0f);p.setColor(0xFF42484D);
  c.drawArc(29,-10,39,27,185,170,false,p);
  c.drawArc(81,-10,91,27,185,170,false,p);

  // Offset paper layers create the thick, curled lower edge and cast shadow.
  p.setStyle(Paint.Style.FILL);
  Path shadow=new Path();shadow.moveTo(-5,16);shadow.lineTo(108,18);shadow.lineTo(98,108);shadow.lineTo(-11,78);shadow.close();
  p.setShadowLayer(8,5,8,0xE0000000);p.setColor(0xFF090B0D);c.drawPath(shadow,p);p.clearShadowLayer();
  Path back=new Path();back.moveTo(-3,12);back.lineTo(106,15);back.lineTo(98,105);back.lineTo(-9,75);back.close();
  p.setShader(new LinearGradient(0,12,0,106,new int[]{0xFF777D82,0xFF303438,0xFF090B0D},null,Shader.TileMode.CLAMP));c.drawPath(back,p);p.setShader(null);
  Path middle=new Path();middle.moveTo(-2,9);middle.lineTo(105,13);middle.lineTo(96,101);middle.lineTo(-8,72);middle.close();
  p.setShader(new LinearGradient(0,9,0,102,new int[]{0xFFF1F2F3,0xFFBFC3C7,0xFF62676C},null,Shader.TileMode.CLAMP));c.drawPath(middle,p);p.setShader(null);

  // Main white page: deliberately skewed quadrilateral, not a rounded rectangle.
  Path page=new Path();page.moveTo(-1,6);page.lineTo(104,11);page.lineTo(94,96);page.lineTo(-7,68);page.close();
  p.setShader(new LinearGradient(0,8,0,98,new int[]{0xFFFFFFFF,0xFFF7F7F7,0xFFD9DCE0},null,Shader.TileMode.CLAMP));c.drawPath(page,p);p.setShader(null);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.0f);p.setColor(0xFFB9BDC1);c.drawPath(page,p);p.setStyle(Paint.Style.FILL);

  // Red month strip with the angled lower edge seen in the original tear-off pad.
  Path red=new Path();red.moveTo(-1,6);red.lineTo(104,11);red.lineTo(99,43);red.lineTo(-5,35);red.close();
  p.setShader(new LinearGradient(0,5,0,45,new int[]{0xFFF32930,0xFFD71922,0xFFB20F18},null,Shader.TileMode.CLAMP));c.drawPath(red,p);p.setShader(null);
  p.setColor(0xFF8F1017);p.setStrokeWidth(1.0f);c.drawLine(-5,35,99,43,p);
  p.setColor(0x66FFFFFF);p.setStrokeWidth(1.5f);c.drawLine(8,9,96,14,p);

  String[] m={"ЯНВ.","ФЕВ.","МАР.","АПР.","МАЙ.","ИЮН.","ИЮЛ.","АВГ.","СЕН.","ОКТ.","НОЯ.","ДЕК."};
  p.setColor(0xFFFFFFFF);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(16);p.setShadowLayer(1.5f,0,1,0x99000000);c.drawText(m[now.get(Calendar.MONTH)],49,31,p);p.clearShadowLayer();

  // Large black date, optically centered on the tilted white sheet.
  p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(48);p.setColor(0x33000000);c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),51,83,p);p.setColor(0xFF08090A);c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),49,81,p);
  c.restore();
 }
}
