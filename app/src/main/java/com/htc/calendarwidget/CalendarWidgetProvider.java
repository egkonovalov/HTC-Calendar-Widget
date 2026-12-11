package com.htc.calendarwidget;
import android.app.PendingIntent; import android.app.AlarmManager; import android.appwidget.AppWidgetManager; import android.appwidget.AppWidgetProvider; import android.content.*; import android.content.pm.PackageManager; import android.database.Cursor; import android.graphics.*; import android.net.Uri; import android.provider.CalendarContract; import android.widget.RemoteViews; import android.view.Gravity; import java.util.Calendar; import java.util.HashSet; import java.util.Set;
public class CalendarWidgetProvider extends AppWidgetProvider {
 private static final int W=513,H=761;
 private static final String ACT_PREV="com.htc.calendarwidget.PREV", ACT_NEXT="com.htc.calendarwidget.NEXT", ACT_MIDNIGHT="com.htc.calendarwidget.MIDNIGHT";
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids){android.content.SharedPreferences sp=c.getSharedPreferences("calendar",0);String key="offset_"+id;if(!sp.contains(key))sp.edit().putInt(key,0).apply();update(c,m,id);}scheduleMidnight(c);}
 @Override public void onReceive(Context c,Intent i){
  super.onReceive(c,i); String a=i.getAction();
  if(ACT_PREV.equals(a)||ACT_NEXT.equals(a)){
   int id=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
   if(id!=AppWidgetManager.INVALID_APPWIDGET_ID){android.content.SharedPreferences sp=c.getSharedPreferences("calendar",0);String key="offset_"+id;int off=sp.getInt(key,0)+(ACT_NEXT.equals(a)?1:-1);sp.edit().putInt(key,off).apply();update(c,AppWidgetManager.getInstance(c),id);} return;
  }
  if(ACT_MIDNIGHT.equals(a)||Intent.ACTION_DATE_CHANGED.equals(a)||Intent.ACTION_TIMEZONE_CHANGED.equals(a)||Intent.ACTION_TIME_CHANGED.equals(a)||Intent.ACTION_BOOT_COMPLETED.equals(a)){AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:m.getAppWidgetIds(new ComponentName(c,CalendarWidgetProvider.class))){if(!Intent.ACTION_BOOT_COMPLETED.equals(a))c.getSharedPreferences("calendar",0).edit().putInt("offset_"+id,0).apply();update(c,m,id);}scheduleMidnight(c);}
 }
 private void scheduleMidnight(Context c){Calendar next=Calendar.getInstance();next.add(Calendar.DAY_OF_MONTH,1);next.set(Calendar.HOUR_OF_DAY,0);next.set(Calendar.MINUTE,0);next.set(Calendar.SECOND,0);next.set(Calendar.MILLISECOND,0);Intent alarm=new Intent(c,CalendarWidgetProvider.class).setAction(ACT_MIDNIGHT);PendingIntent pi=PendingIntent.getBroadcast(c,0,alarm,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am!=null){try{if(android.os.Build.VERSION.SDK_INT>=23)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),pi);else am.setExact(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),pi);}catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),pi);}}}
 private void update(Context c,AppWidgetManager m,int id){
  Calendar real=Calendar.getInstance(), shown=(Calendar)real.clone();shown.set(Calendar.DAY_OF_MONTH,1);shown.add(Calendar.MONTH,c.getSharedPreferences("calendar",0).getInt("offset_"+id,0));
  Set<Integer> eventDays=loadEventDays(c,shown); Bitmap b=draw(shown,real,eventDays,c);RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_placeholder);v.setImageViewBitmap(R.id.calendar_image,b);
  Intent prev=new Intent(c,CalendarWidgetProvider.class).setAction(ACT_PREV).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
  Intent next=new Intent(c,CalendarWidgetProvider.class).setAction(ACT_NEXT).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
  v.setOnClickPendingIntent(R.id.nav_prev,PendingIntent.getBroadcast(c,id*2+1,prev,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  v.setOnClickPendingIntent(R.id.nav_next,PendingIntent.getBroadcast(c,id*2+2,next,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  int[] cells={R.id.date_cell_0,R.id.date_cell_1,R.id.date_cell_2,R.id.date_cell_3,R.id.date_cell_4,R.id.date_cell_5,R.id.date_cell_6,R.id.date_cell_7,R.id.date_cell_8,R.id.date_cell_9,R.id.date_cell_10,R.id.date_cell_11,R.id.date_cell_12,R.id.date_cell_13,R.id.date_cell_14,R.id.date_cell_15,R.id.date_cell_16,R.id.date_cell_17,R.id.date_cell_18,R.id.date_cell_19,R.id.date_cell_20,R.id.date_cell_21,R.id.date_cell_22,R.id.date_cell_23,R.id.date_cell_24,R.id.date_cell_25,R.id.date_cell_26,R.id.date_cell_27,R.id.date_cell_28,R.id.date_cell_29,R.id.date_cell_30,R.id.date_cell_31,R.id.date_cell_32,R.id.date_cell_33,R.id.date_cell_34,R.id.date_cell_35,R.id.date_cell_36,R.id.date_cell_37,R.id.date_cell_38,R.id.date_cell_39,R.id.date_cell_40,R.id.date_cell_41};
  Calendar first=(Calendar)shown.clone();first.set(Calendar.DAY_OF_MONTH,1);int dow=first.get(Calendar.DAY_OF_WEEK);first.add(Calendar.DAY_OF_MONTH,-((dow-Calendar.MONDAY+7)%7));
  for(int k=0;k<42;k++){Calendar target=(Calendar)first.clone();target.add(Calendar.DAY_OF_MONTH,k);Intent open=new Intent(c,EventPermissionActivity.class).putExtra(EventPermissionActivity.EXTRA_DATE_MILLIS,target.getTimeInMillis());open.setData(Uri.parse("htccalendar://transparent/"+id+"/"+k+"/"+target.getTimeInMillis()));v.setOnClickPendingIntent(cells[k],PendingIntent.getActivity(c,id*100+k+5000,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));}
  m.updateAppWidget(id,v);b.recycle();
 }
 private void header(Canvas c,Paint p,Calendar now){
  RectF glass=new RectF(4,28,509,128);
  p.setStyle(Paint.Style.FILL);
  p.setShader(new LinearGradient(0,28,0,104,new int[]{0x665E6973,0x66434D56,0x66303942,0x66202730,0x66404A54},new float[]{0f,.10f,.34f,.72f,1f},Shader.TileMode.CLAMP));
  c.drawRoundRect(glass,17,17,p);p.setShader(null);
  // Smoked-glass reflection: soft bright upper edge fading into the dark chrome.
  p.setShader(new LinearGradient(0,29,0,91,new int[]{0x55FFFFFF,0x25FFFFFF,0x0CFFFFFF,0x00000000},new float[]{0f,.18f,.48f,1f},Shader.TileMode.CLAMP));
  c.drawRoundRect(6,30,507,101,14,14,p);p.setShader(null);
  p.setShader(new LinearGradient(0,29,0,128,new int[]{0x66FFFFFF,0x22FFFFFF,0x00101010},null,Shader.TileMode.CLAMP));
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.15f);c.drawRoundRect(4.7f,28.7f,508.3f,127.5f,16,16,p);p.setShader(null);p.setStyle(Paint.Style.FILL);
  p.setShader(new LinearGradient(0,101,0,128,new int[]{0x88343D46,0x88303942,0x88202730},null,Shader.TileMode.CLAMP));c.drawRect(5,102,508,128,p);p.setShader(null);
  p.setColor(0x667F858A);p.setStrokeWidth(1.0f);c.drawLine(5,101,508,101,p);
  String[] months={"янв.","февр.","мар.","апр.","мая","июня","июля","авг.","сент.","окт.","нояб.","дек."};
  p.setColor(0xFFF4F5F6);p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(28);p.setTextAlign(Paint.Align.LEFT);p.setShadowLayer(2,0,1,0xCC000000);c.drawText(months[now.get(Calendar.MONTH)]+" "+now.get(Calendar.YEAR)+" г.",112,80,p);p.clearShadowLayer();
  p.setShader(new LinearGradient(438,30,438,101,new int[]{0x99FFFFFF,0x44484D52,0x88777D83},null,Shader.TileMode.CLAMP));p.setStrokeWidth(1.2f);c.drawLine(438,30,438,101,p);p.setShader(null);
  p.setColor(0xFFE7E9EB);p.setStrokeWidth(5.5f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
  Path a=new Path();a.moveTo(468,59);a.lineTo(485,76);a.lineTo(468,93);c.drawPath(a,p);p.setStrokeCap(Paint.Cap.BUTT);
  p.setColor(0x80000000);c.drawRect(4,102,509,128,p);p.setColor(0xFF4A4D51);p.setStrokeWidth(1);c.drawLine(4,102,509,102,p);c.drawLine(4,127,509,127,p);
  String[] days={"ПН","ВТ","СР","ЧТ","ПТ","СБ","ВС"};p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(19);for(int i=0;i<7;i++){p.setColor(i>=5?0xFF969DA4:0xFFE8E9EB);c.drawText(days[i],40.5f+i*72.8f,121,p);}
 }
 private Set<Integer> loadEventDays(Context c,Calendar month){
  Set<Integer> result=new HashSet<>();if(c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)return result;
  Calendar first=(Calendar)month.clone();first.set(Calendar.DAY_OF_MONTH,1);int dow=first.get(Calendar.DAY_OF_WEEK);first.add(Calendar.DAY_OF_MONTH,-((dow-Calendar.MONDAY+7)%7));first.set(Calendar.HOUR_OF_DAY,0);first.set(Calendar.MINUTE,0);first.set(Calendar.SECOND,0);first.set(Calendar.MILLISECOND,0);
  Calendar limit=(Calendar)first.clone();limit.add(Calendar.DAY_OF_MONTH,42);Uri.Builder builder=CalendarContract.Instances.CONTENT_URI.buildUpon();ContentUris.appendId(builder,first.getTimeInMillis());ContentUris.appendId(builder,limit.getTimeInMillis());
  try(Cursor cur=c.getContentResolver().query(builder.build(),new String[]{CalendarContract.Instances.BEGIN,CalendarContract.Instances.END},null,null,null)){if(cur!=null)while(cur.moveToNext()){long begin=cur.getLong(0),end=cur.getLong(1);Calendar day=(Calendar)first.clone();for(int i=0;i<42;i++){long ds=day.getTimeInMillis();Calendar next=(Calendar)day.clone();next.add(Calendar.DAY_OF_MONTH,1);if(begin<next.getTimeInMillis()&&end>ds)result.add(day.get(Calendar.YEAR)*1000+day.get(Calendar.DAY_OF_YEAR));day=next;}}}catch(Exception ignored){}return result;
 }
 private Bitmap draw(Calendar now,Calendar real,Set<Integer> eventDays,Context context){
  Bitmap b=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);Bitmap htcToday=BitmapFactory.decodeResource(context.getResources(),R.drawable.htc_calendar_today);Bitmap htcEvent=BitmapFactory.decodeResource(context.getResources(),R.drawable.htc_calendar_event);
  p.setShader(new LinearGradient(0,28,0,750,0x80101010,0x80101010,Shader.TileMode.CLAMP));c.drawRoundRect(3,28,510,750,17,17,p);p.setShader(null);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);p.setShader(new LinearGradient(0,28,0,750,0xFF777777,0xFF111111,Shader.TileMode.CLAMP));c.drawRoundRect(3,28,510,750,17,17,p);p.setShader(null);p.setStyle(Paint.Style.FILL);header(c,p,now);
  // Frosted-glass calendar body: translucent cool graphite tint, soft vertical depth and restrained reflections.
  RectF body=new RectF(5,128,508,738);
  p.setShader(new LinearGradient(0,128,0,738,new int[]{0x443E4B56,0x332E3943,0x38232D37,0x44232C35},new float[]{0f,.22f,.68f,1f},Shader.TileMode.CLAMP));
  c.drawRoundRect(body,2,2,p);p.setShader(null);
  // Broad diffused reflection near the upper glass edge.
  p.setShader(new LinearGradient(0,129,0,285,new int[]{0x36FFFFFF,0x18FFFFFF,0x08FFFFFF,0x00FFFFFF},new float[]{0f,.20f,.58f,1f},Shader.TileMode.CLAMP));
  c.drawRoundRect(6,129,507,285,2,2,p);p.setShader(null);
  // Subtle side sheen and lower smoked-glass depth.
  p.setShader(new LinearGradient(5,0,508,0,new int[]{0x18FFFFFF,0x04FFFFFF,0x00000000,0x06FFFFFF,0x20FFFFFF},new float[]{0f,.08f,.5f,.92f,1f},Shader.TileMode.CLAMP));
  c.drawRoundRect(body,2,2,p);p.setShader(null);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.1f);
  p.setShader(new LinearGradient(0,128,0,738,new int[]{0x66FFFFFF,0x16FFFFFF,0x245C6975,0x44FFFFFF},null,Shader.TileMode.CLAMP));
  c.drawRoundRect(5.5f,128.5f,507.5f,737.5f,2,2,p);p.setShader(null);p.setStyle(Paint.Style.FILL);
  float top=128,rowH=97.5f,left=4,colW=72.14f;
  p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.BUTT);p.setColor(0x665F6266);p.setStrokeWidth(1.0f);
  for(int col=1;col<7;col++){float x=left+col*colW;c.drawLine(x,top,x,top+rowH*6,p);}
  for(int r=1;r<6;r++){float y=top+r*rowH;c.drawLine(left,y,509,y,p);}
  p.setColor(0x185F6266);p.setStrokeWidth(.55f);
  for(int col=1;col<7;col++){float x=left+col*colW+1;c.drawLine(x,top+1,x,top+rowH*6-1,p);}
  for(int r=1;r<6;r++){float y=top+r*rowH+1;c.drawLine(left+1,y,508,y,p);}
  p.setColor(0x885F6266);p.setStrokeWidth(1.0f);c.drawRect(left,top,509,top+rowH*6,p);p.setStyle(Paint.Style.FILL);
  Calendar first=(Calendar)now.clone();first.set(Calendar.DAY_OF_MONTH,1);int dow=first.get(Calendar.DAY_OF_WEEK);first.add(Calendar.DAY_OF_MONTH,-((dow-Calendar.MONDAY+7)%7));
  p.setTextAlign(Paint.Align.CENTER);p.setTextSize(30);p.setTypeface(Typeface.create("sans-serif",0));
  for(int k=0;k<42;k++){Calendar d=(Calendar)first.clone();d.add(Calendar.DAY_OF_MONTH,k);int col=k%7,row=k/7;float x=40.5f+col*72.8f,y=top+row*rowH+rowH*.36f;boolean in=d.get(Calendar.MONTH)==now.get(Calendar.MONTH);boolean isToday=d.get(Calendar.YEAR)==real.get(Calendar.YEAR)&&d.get(Calendar.DAY_OF_YEAR)==real.get(Calendar.DAY_OF_YEAR);boolean hasEvent=eventDays.contains(d.get(Calendar.YEAR)*1000+d.get(Calendar.DAY_OF_YEAR));if(isToday){if(htcToday!=null)c.drawBitmap(htcToday,null,new RectF(x-34.5f,y-51f,x+34.5f,y+51f),p);else today(c,x,y,p);}if(hasEvent){if(htcEvent!=null)c.drawBitmap(htcEvent,null,new RectF(x+15.5f,y-48f,x+35.5f,y-28f),p);else eventCorner(c,x,y,p);}p.setColor(in?0xFFF1F2F3:0xFFAEB3B9);c.drawText(Integer.toString(d.get(Calendar.DAY_OF_MONTH)),x,y+13,p);}
  tear(c,real,p);p.setShader(new LinearGradient(0,738,0,752,new int[]{0xFF343A40,0xFF747A80,0xFF151A20},null,Shader.TileMode.CLAMP));c.drawRoundRect(4,738,509,751,7,7,p);p.setShader(null);p.setColor(0xAA090C10);c.drawRoundRect(7,746,506,754,5,5,p);if(htcToday!=null)htcToday.recycle();if(htcEvent!=null)htcEvent.recycle();return b;
 }
 private void eventCorner(Canvas c,float x,float y,Paint p){float right=x+32,top=y-47;Path corner=new Path();corner.moveTo(right-19,top+1);corner.lineTo(right-1,top+1);corner.lineTo(right-1,top+19);corner.close();p.setShader(new LinearGradient(right-19,top,right,top+19,new int[]{0xFFE1E4E7,0xFF9DA4AA,0xFF626A72},null,Shader.TileMode.CLAMP));c.drawPath(corner,p);p.setShader(null);}
 private void today(Canvas c,float x,float y,Paint p){RectF r=new RectF(x-32,y-47,x+32,y+47);p.setShader(new LinearGradient(r.left,r.top,r.left,r.bottom,new int[]{0x80858585,0x80454545,0x80050505},null,Shader.TileMode.CLAMP));c.drawRoundRect(r,9,9,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.1f);p.setColor(0x809A9A9A);c.drawRoundRect(r,9,9,p);p.setStrokeWidth(1);p.setColor(0x8025282B);c.drawRoundRect(r.left+3,r.top+3,r.right-3,r.bottom-3,7,7,p);p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,r.top,0,r.top+17,0x33FFFFFF,0x00FFFFFF,Shader.TileMode.CLAMP));c.drawRoundRect(r.left+4,r.top+3,r.right-4,r.top+23,6,6,p);p.setShader(null);Path corner=new Path();corner.moveTo(r.right-22,r.top+1);corner.lineTo(r.right-1,r.top+1);corner.lineTo(r.right-1,r.top+22);corner.close();p.setShader(new LinearGradient(r.right-22,r.top,r.right,r.top+22,new int[]{0xFFB4F000,0xFF65B900,0xFF3D8700},null,Shader.TileMode.CLAMP));c.drawPath(corner,p);p.setShader(null);}
 private void tear(Canvas c,Calendar now,Paint p){
  c.save();c.scale(0.76f,0.76f,55,52);c.rotate(7,55,52);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5.2f);p.setShader(new LinearGradient(0,0,0,34,new int[]{0xFF171A1D,0xFFE6E8EA,0xFF55595D},null,Shader.TileMode.CLAMP));c.drawOval(27,-8,42,34,p);c.drawOval(76,-8,91,34,p);p.setShader(null);
  p.setStrokeWidth(1.3f);p.setColor(0xFF171A1D);c.drawOval(27,-8,42,34,p);c.drawOval(76,-8,91,34,p);
  p.setStyle(Paint.Style.FILL);p.setShadowLayer(7,4,7,0xD9000000);p.setColor(0xFF08090A);c.drawRoundRect(3,22,109,112,5,5,p);p.clearShadowLayer();
  p.setColor(0xFF6E7378);c.drawRoundRect(1,15,105,106,5,5,p);p.setShader(new LinearGradient(0,16,0,108,new int[]{0xFFFFFFFF,0xFFF5F5F5,0xFFD9DBDE},null,Shader.TileMode.CLAMP));c.drawRoundRect(4,12,102,103,4,4,p);p.setShader(null);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);p.setColor(0xFF969A9E);c.drawRoundRect(4,12,102,103,4,4,p);p.setStyle(Paint.Style.FILL);
  Path red=new Path();red.moveTo(1,13);red.lineTo(106,15);red.lineTo(98,49);red.lineTo(-5,43);red.close();p.setShader(new LinearGradient(0,12,0,50,new int[]{0xFFF02B32,0xFFD51D26,0xFF9B111A},null,Shader.TileMode.CLAMP));c.drawPath(red,p);p.setShader(null);
  p.setColor(0xFF790D14);p.setStrokeWidth(1.2f);c.drawLine(-4,43,99,49,p);p.setColor(0x66FFFFFF);c.drawLine(7,16,98,18,p);
  p.setColor(Color.WHITE);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(15);String[] m={"ЯНВ.","ФЕВ.","МАР.","АПР.","МАЙ.","ИЮН.","ИЮЛ.","АВГ.","СЕН.","ОКТ.","НОЯ.","ДЕК."};c.drawText(m[now.get(Calendar.MONTH)],50,37,p);
  p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(44);p.setColor(0x33000000);c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),53,87,p);p.setColor(0xFF08090A);c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),51,85,p);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);p.setColor(0xFFE8EAEC);c.drawArc(29,-7,40,32,185,165,false,p);c.drawArc(78,-7,89,32,185,165,false,p);p.setStyle(Paint.Style.FILL);c.restore();
 }
}
