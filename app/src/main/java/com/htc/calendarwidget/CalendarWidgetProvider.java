package com.htc.calendarwidget;
import android.app.PendingIntent; import android.appwidget.AppWidgetManager; import android.appwidget.AppWidgetProvider; import android.content.*; import android.content.pm.PackageManager; import android.database.Cursor; import android.graphics.*; import android.net.Uri; import android.provider.CalendarContract; import android.widget.RemoteViews; import android.view.Gravity; import java.time.LocalDate; import java.time.ZoneId; import java.text.DateFormatSymbols; import java.text.SimpleDateFormat; import java.util.Calendar; import java.util.HashSet; import java.util.List; import java.util.Locale; import java.util.Set;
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
  int weekStart=getWeekStartDay(c); LocalDate today=LocalDate.now();
  List<OriginalMonthGrid.DayCell> cells=OriginalMonthGrid.build(shown.get(Calendar.YEAR),shown.get(Calendar.MONTH),weekStart,today,null);
  Set<LocalDate> eventDates=loadEventDays(c,cells);
  cells=OriginalMonthGrid.build(shown.get(Calendar.YEAR),shown.get(Calendar.MONTH),weekStart,today,eventDates);
  Bitmap b=draw(c,shown,real,cells,weekStart);RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_placeholder);v.setImageViewBitmap(R.id.calendar_image,b);
  Intent prev=new Intent(c,CalendarWidgetProvider.class).setAction(ACT_PREV).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
  Intent next=new Intent(c,CalendarWidgetProvider.class).setAction(ACT_NEXT).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
  v.setOnClickPendingIntent(R.id.nav_prev,PendingIntent.getBroadcast(c,id*2+1,prev,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  v.setOnClickPendingIntent(R.id.nav_next,PendingIntent.getBroadcast(c,id*2+2,next,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  // Each date cell is an independent hit target, matching the original HTC grid behavior.
  for(int index=0;index<cells.size();index++){
   LocalDate date=cells.get(index).date;long millis=date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
   Intent openDay=new Intent(Intent.ACTION_VIEW,Uri.parse(CalendarDayUris.calendarTime(millis)));\n   if(openDay.resolveActivity(c.getPackageManager())==null)openDay.setData(Uri.parse(CalendarDayUris.dayEventsList(millis)));\n   openDay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   PendingIntent dayIntent=PendingIntent.getActivity(c,id*100+index,openDay,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   int viewId=c.getResources().getIdentifier("day_"+index,"id",c.getPackageName());
   if(viewId!=0)v.setOnClickPendingIntent(viewId,dayIntent);
  }
  m.updateAppWidget(id,v);b.recycle();
 }
 private void header(Canvas c,Paint p,Calendar now,int weekStart){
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
  String monthTitle=new SimpleDateFormat("MMMM yyyy",Locale.getDefault()).format(now.getTime());
  p.setColor(0xFFF4F5F6);p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(28);p.setTextAlign(Paint.Align.LEFT);p.setShadowLayer(2,0,1,0xCC000000);c.drawText(monthTitle,112,80,p);p.clearShadowLayer();
  p.setShader(new LinearGradient(438,30,438,101,new int[]{0x99FFFFFF,0x44484D52,0x88777D83},null,Shader.TileMode.CLAMP));p.setStrokeWidth(1.2f);c.drawLine(438,30,438,101,p);p.setShader(null);
  p.setColor(0xFFE7E9EB);p.setStrokeWidth(5.5f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
  Path back=new Path();back.moveTo(45,59);back.lineTo(28,76);back.lineTo(45,93);c.drawPath(back,p);
  Path a=new Path();a.moveTo(468,59);a.lineTo(485,76);a.lineTo(468,93);c.drawPath(a,p);p.setStrokeCap(Paint.Cap.BUTT);
  p.setColor(0x80000000);c.drawRect(4,102,509,128,p);p.setColor(0xFF4A4D51);p.setStrokeWidth(1);c.drawLine(4,102,509,102,p);c.drawLine(4,127,509,127,p);
  String[] dayNames=DateFormatSymbols.getInstance(Locale.getDefault()).getShortWeekdays();p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(19);for(int i=0;i<7;i++){int day=((weekStart-1+i)%7)+1;String label=dayNames[day].toUpperCase(Locale.getDefault());p.setColor(day==Calendar.SATURDAY||day==Calendar.SUNDAY?0xFF969DA4:0xFFE8E9EB);c.drawText(label,40.5f+i*72.8f,121,p);}
 }
 private int getWeekStartDay(Context c){
  int fallback=Calendar.getInstance().getFirstDayOfWeek();
  return OriginalMonthGrid.normalizeWeekStart(android.provider.Settings.System.getInt(c.getContentResolver(),"calendar_start_weekday",fallback));
 }
 private Set<LocalDate> loadEventDays(Context c,List<OriginalMonthGrid.DayCell> cells){
  Set<LocalDate> result=new HashSet<>();if(c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)return result;
  LocalDate firstDate=cells.get(0).date;int dayCount=cells.size();
  ZoneId zone=ZoneId.systemDefault();long start=firstDate.atStartOfDay(zone).toInstant().toEpochMilli();long limit=firstDate.plusDays(dayCount).atStartOfDay(zone).toInstant().toEpochMilli();
  Uri.Builder builder=CalendarContract.Instances.CONTENT_URI.buildUpon();ContentUris.appendId(builder,start);ContentUris.appendId(builder,limit);
  // Original EventDays.query returned Julian-day ranges; query all 42 visible dates.
  final int julianOffset=2440588;
  int gridStart=(int)(firstDate.toEpochDay()+julianOffset),gridEnd=gridStart+dayCount-1;
  try(Cursor cur=c.getContentResolver().query(builder.build(),new String[]{CalendarContract.Instances.START_DAY,CalendarContract.Instances.END_DAY},null,null,null)){
   if(cur!=null)while(cur.moveToNext()){
    int eventStart=cur.getInt(0),eventEnd=cur.getInt(1);
    int from=Math.max(gridStart,eventStart),to=Math.min(gridEnd,eventEnd);
    for(int day=from;day<=to;day++)result.add(LocalDate.ofEpochDay((long)day-julianOffset));
   }
  }catch(Exception ignored){}return result;
 }
 private Bitmap draw(Context context,Calendar now,Calendar real,List<OriginalMonthGrid.DayCell> cells,int weekStart){
  Bitmap b=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  p.setShader(new LinearGradient(0,28,0,750,0x80101010,0x80101010,Shader.TileMode.CLAMP));c.drawRoundRect(3,28,510,750,17,17,p);p.setShader(null);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);p.setShader(new LinearGradient(0,28,0,750,0xFF777777,0xFF111111,Shader.TileMode.CLAMP));c.drawRoundRect(3,28,510,750,17,17,p);p.setShader(null);p.setStyle(Paint.Style.FILL);header(c,p,now,weekStart);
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
  p.setTextAlign(Paint.Align.CENTER);p.setTextSize(30);p.setTypeface(Typeface.create("sans-serif",0));
  Bitmap todayAsset=BitmapFactory.decodeResource(context.getResources(),R.drawable.htc_calendar_today);
  Bitmap eventAsset=BitmapFactory.decodeResource(context.getResources(),R.drawable.htc_calendar_green_indicator);
  for(OriginalMonthGrid.DayCell day:cells){int col=day.column,row=day.row;float x=40.5f+col*72.8f,y=top+row*rowH+rowH*.36f;
   if(day.today){if(todayAsset!=null)c.drawBitmap(todayAsset,null,new RectF(x-34.5f,y-51f,x+34.5f,y+51f),p);else today(c,x,y,p);}
   if(day.hasEvents){if(eventAsset!=null)c.drawBitmap(eventAsset,null,new RectF(x+14.5f,y-51f,x+34.5f,y-31f),p);else eventCorner(c,x,y,p);}
   p.setColor(day.inCurrentMonth?0xFFF1F2F3:0xFFAEB3B9);c.drawText(Integer.toString(day.dayOfMonth),x,y+13,p);
  }
  if(todayAsset!=null)todayAsset.recycle();if(eventAsset!=null)eventAsset.recycle();
  tear(c,real,p);p.setShader(new LinearGradient(0,738,0,752,new int[]{0xFF343A40,0xFF747A80,0xFF151A20},null,Shader.TileMode.CLAMP));c.drawRoundRect(4,738,509,751,7,7,p);p.setShader(null);p.setColor(0xAA090C10);c.drawRoundRect(7,746,506,754,5,5,p);return b;
 }
 private void eventCorner(Canvas c,float x,float y,Paint p){float right=x+32,top=y-47;Path corner=new Path();corner.moveTo(right-19,top+1);corner.lineTo(right-1,top+1);corner.lineTo(right-1,top+19);corner.close();p.setShader(new LinearGradient(right-19,top,right,top+19,new int[]{0xFFE1E4E7,0xFF9DA4AA,0xFF626A72},null,Shader.TileMode.CLAMP));c.drawPath(corner,p);p.setShader(null);}
 private void today(Canvas c,float x,float y,Paint p){RectF r=new RectF(x-32,y-47,x+32,y+47);p.setShader(new LinearGradient(r.left,r.top,r.left,r.bottom,new int[]{0x80858585,0x80454545,0x80050505},null,Shader.TileMode.CLAMP));c.drawRoundRect(r,9,9,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.1f);p.setColor(0x809A9A9A);c.drawRoundRect(r,9,9,p);p.setStrokeWidth(1);p.setColor(0x8025282B);c.drawRoundRect(r.left+3,r.top+3,r.right-3,r.bottom-3,7,7,p);p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,r.top,0,r.top+17,0x33FFFFFF,0x00FFFFFF,Shader.TileMode.CLAMP));c.drawRoundRect(r.left+4,r.top+3,r.right-4,r.top+23,6,6,p);p.setShader(null);Path corner=new Path();corner.moveTo(r.right-22,r.top+1);corner.lineTo(r.right-1,r.top+1);corner.lineTo(r.right-1,r.top+22);corner.close();p.setShader(new LinearGradient(r.right-22,r.top,r.right,r.top+22,new int[]{0xFFB4F000,0xFF65B900,0xFF3D8700},null,Shader.TileMode.CLAMP));c.drawPath(corner,p);p.setShader(null);}
 private void tear(Canvas c,Calendar now,Paint p){
  // HTC-style tear-off date: a strongly tilted sheet, raised red month flap,
  // twin metal rings and a layered paper edge.
  c.save();
  c.rotate(13f,52f,53f);
  Path pageShadow=new Path();pageShadow.moveTo(2,31);pageShadow.lineTo(109,43);pageShadow.lineTo(79,108);pageShadow.lineTo(-8,91);pageShadow.close();
  p.setStyle(Paint.Style.FILL);p.setShadowLayer(8f,5f,8f,0xE6000000);p.setColor(0xFF08090B);c.drawPath(pageShadow,p);p.clearShadowLayer();
  Path pageEdge=new Path();pageEdge.moveTo(0,26);pageEdge.lineTo(106,39);pageEdge.lineTo(77,103);pageEdge.lineTo(-10,86);pageEdge.close();
  p.setShader(new LinearGradient(0,25,0,105,new int[]{0xFF85898D,0xFF34383C,0xFFB9BDC0,0xFF55595D},null,Shader.TileMode.CLAMP));c.drawPath(pageEdge,p);p.setShader(null);
  Path paper=new Path();paper.moveTo(4,21);paper.lineTo(103,34);paper.lineTo(75,97);paper.lineTo(-5,82);paper.close();
  p.setShader(new LinearGradient(0,22,0,98,new int[]{0xFFFFFFFF,0xFFF8F8F7,0xFFE4E5E5,0xFFC9CCCE},null,Shader.TileMode.CLAMP));c.drawPath(paper,p);p.setShader(null);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.1f);p.setColor(0xFF9A9DA0);c.drawPath(paper,p);p.setStyle(Paint.Style.FILL);
  // Two curved chrome wire loops, visible above the red tab.
  p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(5.4f);
  p.setShader(new LinearGradient(0,-5,0,31,new int[]{0xFF25292D,0xFFF4F5F6,0xFF73787D,0xFF202428},null,Shader.TileMode.CLAMP));
  c.drawArc(25,-12,43,34,188,166,false,p);c.drawArc(76,-7,94,39,188,166,false,p);p.setShader(null);
  p.setStrokeWidth(1.3f);p.setColor(0xFF24282C);c.drawArc(25,-12,43,34,188,166,false,p);c.drawArc(76,-7,94,39,188,166,false,p);p.setStyle(Paint.Style.FILL);p.setStrokeCap(Paint.Cap.BUTT);
  Path flap=new Path();flap.moveTo(8,8);flap.lineTo(109,25);flap.lineTo(99,57);flap.lineTo(-2,39);flap.close();
  p.setShader(new LinearGradient(0,7,0,58,new int[]{0xFFF33B40,0xFFE21F28,0xFFB20F19,0xFF870B13},new float[]{0f,.42f,.82f,1f},Shader.TileMode.CLAMP));c.drawPath(flap,p);p.setShader(null);
  p.setColor(0xFF760A12);p.setStrokeWidth(1.2f);c.drawLine(-2,39,99,57,p);
  p.setShader(new LinearGradient(8,8,109,25,new int[]{0x00FFFFFF,0x88FFFFFF,0x00FFFFFF},null,Shader.TileMode.CLAMP));p.setStrokeWidth(1.5f);c.drawLine(10,11,105,27,p);p.setShader(null);
  p.setColor(Color.WHITE);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(15.5f);
  String[] m={"JAN","FEB","MAR","APR","MAY","JUN","JUL","AUG","SEP","OCT","NOV","DEC"};c.drawText(m[now.get(Calendar.MONTH)],53,35,p);
  p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(43);p.setColor(0x33000000);c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),54,88,p);p.setColor(0xFF050607);c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),51,85,p);
  // Fine highlight along the lower paper edge gives the original layered look.
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2f);p.setColor(0x99FFFFFF);c.drawLine(-4,83,74,98,p);p.setStyle(Paint.Style.FILL);
  c.restore();
 }
}
