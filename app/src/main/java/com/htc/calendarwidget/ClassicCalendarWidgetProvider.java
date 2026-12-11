package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.graphics.*;
import android.widget.RemoteViews;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

public class ClassicCalendarWidgetProvider extends AppWidgetProvider {
    private static final int W=513, H=820;
    private static final String PREV="com.htc.calendarwidget.CLASSIC_PREV", NEXT="com.htc.calendarwidget.CLASSIC_NEXT", ACT_MIDNIGHT="com.htc.calendarwidget.CLASSIC_MIDNIGHT", SHARED_MIDNIGHT="com.htc.calendarwidget.MIDNIGHT";
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for(int id:ids){String k="classic_offset_"+id; if(!c.getSharedPreferences("calendar",0).contains(k)) c.getSharedPreferences("calendar",0).edit().putInt(k,0).apply(); update(c,m,id);} scheduleMidnight(c);
    }
    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c,i); String a=i.getAction();
        if(PREV.equals(a)||NEXT.equals(a)){
            int id=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
            if(id!=AppWidgetManager.INVALID_APPWIDGET_ID){String k="classic_offset_"+id; int off=c.getSharedPreferences("calendar",0).getInt(k,0)+(NEXT.equals(a)?1:-1); c.getSharedPreferences("calendar",0).edit().putInt(k,off).apply(); update(c,AppWidgetManager.getInstance(c),id);}
        } else if(ACT_MIDNIGHT.equals(a)||SHARED_MIDNIGHT.equals(a)||Intent.ACTION_DATE_CHANGED.equals(a)||Intent.ACTION_TIMEZONE_CHANGED.equals(a)||Intent.ACTION_TIME_CHANGED.equals(a)||Intent.ACTION_BOOT_COMPLETED.equals(a)){
            AppWidgetManager m=AppWidgetManager.getInstance(c); for(int id:m.getAppWidgetIds(new ComponentName(c,ClassicCalendarWidgetProvider.class))){if(!Intent.ACTION_BOOT_COMPLETED.equals(a))c.getSharedPreferences("calendar",0).edit().putInt("classic_offset_"+id,0).apply();update(c,m,id);} scheduleMidnight(c);
        }
    }
    private void scheduleMidnight(Context c){Calendar next=Calendar.getInstance();next.add(Calendar.DAY_OF_MONTH,1);next.set(Calendar.HOUR_OF_DAY,0);next.set(Calendar.MINUTE,0);next.set(Calendar.SECOND,0);next.set(Calendar.MILLISECOND,0);Intent alarm=new Intent(c,ClassicCalendarWidgetProvider.class).setAction(ACT_MIDNIGHT);PendingIntent pi=PendingIntent.getBroadcast(c,0,alarm,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am!=null){try{if(android.os.Build.VERSION.SDK_INT>=23)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),pi);else am.setExact(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),pi);}catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),pi);}}}
    private void update(Context c,AppWidgetManager m,int id){
        Calendar now=Calendar.getInstance(), shown=(Calendar)now.clone(); shown.set(Calendar.DAY_OF_MONTH,1); shown.add(Calendar.MONTH,c.getSharedPreferences("calendar",0).getInt("classic_offset_"+id,0));
        Set<Integer> eventDays=loadEventDays(c,shown);
        Bitmap b=draw(shown,now,eventDays,c); RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_classic_calendar);
        v.setImageViewBitmap(R.id.classic_calendar_image,b);
        Intent p=new Intent(c,ClassicCalendarWidgetProvider.class).setAction(PREV).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
        Intent n=new Intent(c,ClassicCalendarWidgetProvider.class).setAction(NEXT).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
        v.setOnClickPendingIntent(R.id.classic_tear_click,PendingIntent.getBroadcast(c,id*2+100,p,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.classic_nav_next,PendingIntent.getBroadcast(c,id*2+101,n,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        int[] cells={R.id.classic_date_cell_0,R.id.classic_date_cell_1,R.id.classic_date_cell_2,R.id.classic_date_cell_3,R.id.classic_date_cell_4,R.id.classic_date_cell_5,R.id.classic_date_cell_6,R.id.classic_date_cell_7,R.id.classic_date_cell_8,R.id.classic_date_cell_9,R.id.classic_date_cell_10,R.id.classic_date_cell_11,R.id.classic_date_cell_12,R.id.classic_date_cell_13,R.id.classic_date_cell_14,R.id.classic_date_cell_15,R.id.classic_date_cell_16,R.id.classic_date_cell_17,R.id.classic_date_cell_18,R.id.classic_date_cell_19,R.id.classic_date_cell_20,R.id.classic_date_cell_21,R.id.classic_date_cell_22,R.id.classic_date_cell_23,R.id.classic_date_cell_24,R.id.classic_date_cell_25,R.id.classic_date_cell_26,R.id.classic_date_cell_27,R.id.classic_date_cell_28,R.id.classic_date_cell_29,R.id.classic_date_cell_30,R.id.classic_date_cell_31,R.id.classic_date_cell_32,R.id.classic_date_cell_33,R.id.classic_date_cell_34,R.id.classic_date_cell_35,R.id.classic_date_cell_36,R.id.classic_date_cell_37,R.id.classic_date_cell_38,R.id.classic_date_cell_39,R.id.classic_date_cell_40,R.id.classic_date_cell_41};
        Calendar first=(Calendar)shown.clone();first.set(Calendar.DAY_OF_MONTH,1);int dow=first.get(Calendar.DAY_OF_WEEK);first.add(Calendar.DAY_OF_MONTH,-((dow-Calendar.MONDAY+7)%7));
        for(int k=0;k<42;k++){Calendar target=(Calendar)first.clone();target.add(Calendar.DAY_OF_MONTH,k);Intent open=new Intent(c,EventPermissionActivity.class).putExtra(EventPermissionActivity.EXTRA_DATE_MILLIS,target.getTimeInMillis());open.setData(Uri.parse("htccalendar://classic/"+id+"/"+k+"/"+target.getTimeInMillis()));v.setOnClickPendingIntent(cells[k],PendingIntent.getActivity(c,id*100+k+10000,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));}
        m.updateAppWidget(id,v); // Keep bitmap alive for RemoteViews host rendering.
    }
    private Bitmap draw(Calendar month, Calendar today,Set<Integer> eventDays,Context context){
        Bitmap b=Bitmap.createBitmap(320,512,Bitmap.Config.ARGB_8888); Canvas c=new Canvas(b); c.scale(320f/W,512f/H); Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG); Bitmap htcToday=BitmapFactory.decodeResource(context.getResources(),R.drawable.htc_calendar_today); Bitmap htcEvent=BitmapFactory.decodeResource(context.getResources(),R.drawable.htc_calendar_event);
        // Rounded dark HTC-style outer frame.
        p.setShader(new LinearGradient(0,0,0,H,new int[]{0xFF55585A,0xFF16191B,0xFF090A0B},null,Shader.TileMode.CLAMP)); c.drawRoundRect(2,18,W-2,H-3,18,18,p); p.setShader(null);
        p.setColor(0xFF111315); c.drawRoundRect(4,20,W-4,H-5,15,15,p);
        // Dark graphite header: broad, soft, gently irregular horizontal bands.
        // Keep the low-contrast matte finish of the approved reference texture.
        p.setShader(new LinearGradient(0,20,0,122,new int[]{0xFF202224,0xFF303234,0xFF292B2D,0xFF1B1D1F},null,Shader.TileMode.CLAMP)); c.drawRoundRect(4,20,W-4,122,16,16,p); p.setShader(null);
        c.save(); Path headerClip=new Path(); headerClip.addRoundRect(new RectF(4,20,W-4,122),16,16,Path.Direction.CW); c.clipPath(headerClip);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        for(int row=0;row<18;row++){
            float baseY=24+row*5.35f;
            Path ridge=new Path();
            for(int x=5;x<=W-5;x+=3){
                float wave=(float)Math.sin((x/43.0)+(row*0.19))*0.95f
                         +(float)Math.sin((x/101.0)+(row*0.31))*0.48f
                         +x*0.0045f;
                float yy=baseY+wave;
                if(x==5) ridge.moveTo(x,yy); else ridge.lineTo(x,yy);
            }
            // Soft dark trough and a restrained graphite highlight form each broad band.
            p.setColor(0x35070809); p.setStrokeWidth(4.4f); c.drawPath(ridge,p);
            p.setColor((row%2==0)?0x39777A7D:0x315F6265); p.setStrokeWidth(2.15f); c.drawPath(ridge,p);
            p.setColor(0x18585B5E); p.setStrokeWidth(0.9f); c.drawPath(ridge,p);
        }
        p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT);
        // Very soft sheen; avoid metallic shine or sharp woven highlights.
        p.setShader(new LinearGradient(0,20,0,122,new int[]{0x18FFFFFF,0x05000000,0x00000000,0x28000000},null,Shader.TileMode.CLAMP));c.drawRect(4,20,W-4,122,p);p.setShader(null);c.restore();
        p.setColor(0xFF090A0B);p.setStrokeWidth(1);c.drawLine(4,121,W-4,121,p);
        p.setColor(0xFF090A0B); c.drawRect(4,120,W-4,123,p);
        // Month title.
        String[] months={"январь","февраль","март","апрель","май","июнь","июль","август","сентябрь","октябрь","ноябрь","декабрь"};
        p.setColor(Color.WHITE); p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL)); p.setTextSize(34); p.setTextAlign(Paint.Align.LEFT); p.setShadowLayer(2,0,1,0x99000000);
        c.drawText(months[month.get(Calendar.MONTH)]+" "+month.get(Calendar.YEAR),118,78,p); p.clearShadowLayer();
        // Next chevron and divider.
        p.setColor(0xFF77797B); p.setStrokeWidth(1); c.drawLine(448,30,448,110,p);
        p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6); p.setStrokeCap(Paint.Cap.SQUARE); p.setStrokeJoin(Paint.Join.MITER); Path arrow=new Path(); arrow.moveTo(474,48); arrow.lineTo(496,71); arrow.lineTo(474,94); c.drawPath(arrow,p); p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT);
        // Tear-off calendar icon.
        drawTear(c,p,today);
        // Weekday strip.
        p.setShader(new LinearGradient(0,123,0,154,new int[]{0xFFF5F4F1,0xFFE1E0DC},null,Shader.TileMode.CLAMP)); c.drawRect(4,123,W-4,154,p); p.setShader(null);
        String[] days={"пн","вт","ср","чт","пт","сб","вс"}; p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD)); p.setTextSize(18);
        float col=W/7f;
        for(int i=0;i<7;i++){p.setColor((i==5||i==6)?0xFF9A9A9A:0xFF4C4C4C); c.drawText(days[i],col*(i+.5f),143,p);}
        p.setColor(0xFFC8C7C3); p.setStrokeWidth(1); c.drawLine(4,154,W-4,154,p);
        // Ivory calendar cells, six complete weeks, Monday first.
        p.setColor(0xFFF8F4F1); c.drawRect(4,155,W-4,H-20,p);
        float top=155, rowH=(H-175)/6f;
        Calendar first=(Calendar)month.clone(); first.set(Calendar.DAY_OF_MONTH,1); int dow=first.get(Calendar.DAY_OF_WEEK); int mondayOffset=(dow-Calendar.MONDAY+7)%7; first.add(Calendar.DAY_OF_MONTH,-mondayOffset);
        p.setStrokeWidth(0.8f); p.setColor(0xFFD2D0CC);
        for(int i=1;i<7;i++)c.drawLine(4+i*col,155,4+i*col,H-20,p);
        for(int i=1;i<6;i++)c.drawLine(4,top+i*rowH,W-4,top+i*rowH,p);
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL)); p.setTextSize(30);
        for(int k=0;k<42;k++){
            Calendar d=(Calendar)first.clone(); d.add(Calendar.DAY_OF_MONTH,k); int r=k/7,cc=k%7;
            float x=4+col*(cc+.5f), y=top+r*rowH+rowH*.58f;
            boolean in=d.get(Calendar.MONTH)==month.get(Calendar.MONTH)&&d.get(Calendar.YEAR)==month.get(Calendar.YEAR);
            boolean isToday=d.get(Calendar.YEAR)==today.get(Calendar.YEAR)&&d.get(Calendar.DAY_OF_YEAR)==today.get(Calendar.DAY_OF_YEAR);
            boolean hasEvent=eventDays.contains(d.get(Calendar.YEAR)*1000+d.get(Calendar.DAY_OF_YEAR));
            if(isToday){if(htcToday!=null)c.drawBitmap(htcToday,null,new RectF(x-34.5f,top+r*rowH+3,x+34.5f,top+(r+1)*rowH-3),p);else drawBlueCircle(c,x,y-10,p);}
            if(hasEvent){float eventRight=4+col*(cc+1);if(htcEvent!=null)c.drawBitmap(htcEvent,null,new RectF(eventRight-20,top+r*rowH+2,eventRight,top+r*rowH+22),p);else drawEventCorner(c,eventRight-3,top+r*rowH+3,p);}
            p.setColor(in?0xFF202020:0xFFAAAAAA); p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
            c.drawText(Integer.toString(d.get(Calendar.DAY_OF_MONTH)),x,y,p);
        }
        // Dark bottom trim.
        p.setShader(new LinearGradient(0,H-21,0,H-2,new int[]{0xFF111315,0xFF424548,0xFF191B1D},null,Shader.TileMode.CLAMP)); c.drawRoundRect(4,H-22,W-4,H-3,7,7,p); p.setShader(null);
        c.save(); Path trimClip=new Path(); trimClip.addRoundRect(new RectF(4,H-22,W-4,H-3),7,7,Path.Direction.CW); c.clipPath(trimClip); p.setStrokeWidth(1f); for(int x=-100;x<W+100;x+=4){p.setColor(0x28494C4F);c.drawLine(x,H-3,x+28,H-22,p);p.setColor(0x3A777A7D);c.drawLine(x+2,H-3,x+30,H-22,p);} c.restore();
        p.setColor(0xFF08090A); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); c.drawRoundRect(2,18,W-2,H-3,18,18,p); p.setStyle(Paint.Style.FILL); if(htcToday!=null)htcToday.recycle(); if(htcEvent!=null)htcEvent.recycle();
        return b;
    }
    private Set<Integer> loadEventDays(Context c,Calendar month){
        Set<Integer> result=new HashSet<>();
        if(c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)return result;
        Calendar first=(Calendar)month.clone(); first.set(Calendar.DAY_OF_MONTH,1);
        int dow=first.get(Calendar.DAY_OF_WEEK); first.add(Calendar.DAY_OF_MONTH,-((dow-Calendar.MONDAY+7)%7));
        first.set(Calendar.HOUR_OF_DAY,0); first.set(Calendar.MINUTE,0); first.set(Calendar.SECOND,0); first.set(Calendar.MILLISECOND,0);
        Calendar limit=(Calendar)first.clone(); limit.add(Calendar.DAY_OF_MONTH,42);
        Uri.Builder builder=CalendarContract.Instances.CONTENT_URI.buildUpon();
        android.content.ContentUris.appendId(builder,first.getTimeInMillis()); android.content.ContentUris.appendId(builder,limit.getTimeInMillis());
        try(Cursor cur=c.getContentResolver().query(builder.build(),new String[]{CalendarContract.Instances.BEGIN,CalendarContract.Instances.END},null,null,null)){
            if(cur!=null)while(cur.moveToNext()){
                long begin=cur.getLong(0),end=cur.getLong(1); Calendar day=(Calendar)first.clone();
                for(int i=0;i<42;i++){long ds=day.getTimeInMillis();Calendar next=(Calendar)day.clone();next.add(Calendar.DAY_OF_MONTH,1);
                    if(begin<next.getTimeInMillis()&&end>ds)result.add(day.get(Calendar.YEAR)*1000+day.get(Calendar.DAY_OF_YEAR));day=next;}
            }
        }catch(Exception ignored){}
        return result;
    }
    private void drawEventCorner(Canvas c,float right,float top,Paint p){
        Path corner=new Path();corner.moveTo(right-17,top);corner.lineTo(right,top);corner.lineTo(right,top+17);corner.close();
        p.setShader(new LinearGradient(right-17,top,right,top+17,new int[]{0xFFE1E1E1,0xFFB8B8B8,0xFF858585},null,Shader.TileMode.CLAMP));
        c.drawPath(corner,p);p.setShader(null);
    }
    private void drawBlueCircle(Canvas c,float x,float y,Paint p){
        // Hand-painted HTC cyan marker, matching the approved visual mockup.
        c.save();
        c.rotate(-8.0f,x,y);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setShader(null);
        p.clearShadowLayer();

        // Main open-feeling loop: deliberately asymmetric with a slightly flatter right edge.
        p.setColor(0xFF20A9D4);
        p.setStrokeWidth(6.8f);
        Path main=new Path();
        main.moveTo(x-39,y+4);
        main.cubicTo(x-39,y-10,x-30,y-23,x-15,y-28);
        main.cubicTo(x-1,y-34,x+18,y-31,x+31,y-20);
        main.cubicTo(x+41,y-11,x+42,y+3,x+34,y+14);
        main.cubicTo(x+25,y+26,x+8,y+31,x-8,y+29);
        main.cubicTo(x-23,y+27,x-36,y+18,x-39,y+7);
        c.drawPath(main,p);

        // Upper edge is retraced in places, like two quick marker passes.
        p.setColor(0xFF31B9E1);
        p.setStrokeWidth(3.8f);
        Path upper=new Path();
        upper.moveTo(x-36,y-3);
        upper.cubicTo(x-31,y-17,x-19,y-27,x-5,y-30);
        upper.cubicTo(x+8,y-34,x+23,y-27,x+31,y-19);
        upper.moveTo(x-23,y-22);
        upper.cubicTo(x-12,y-31,x+1,y-33,x+12,y-30);
        c.drawPath(upper,p);

        // The lower-left turn is broader and more saturated, as in the original swash.
        p.setColor(0xFF159CC8);
        p.setStrokeWidth(5.8f);
        Path lower=new Path();
        lower.moveTo(x-38,y+2);
        lower.cubicTo(x-37,y+15,x-26,y+25,x-13,y+29);
        lower.cubicTo(x-1,y+33,x+13,y+30,x+22,y+24);
        c.drawPath(lower,p);

        // Broken short strokes create uneven ink density and a softly ragged edge.
        p.setColor(0xFF29B2DC);
        p.setStrokeWidth(2.0f);
        Path grain=new Path();
        grain.moveTo(x-34,y-13);
        grain.cubicTo(x-30,y-21,x-24,y-25,x-18,y-28);
        grain.moveTo(x-31,y+13);
        grain.cubicTo(x-27,y+21,x-20,y+25,x-13,y+27);
        grain.moveTo(x-12,y-31);
        grain.cubicTo(x-4,y-34,x+4,y-34,x+10,y-32);
        grain.moveTo(x+26,y-23);
        grain.cubicTo(x+34,y-16,x+38,y-7,x+38,y+1);
        grain.moveTo(x+34,y+10);
        grain.cubicTo(x+29,y+19,x+22,y+24,x+15,y+27);
        c.drawPath(grain,p);

        // Tiny interruptions and overlapping dabs avoid a mechanically smooth outline.
        p.setStrokeWidth(1.3f);
        p.setColor(0xFF55C6E8);
        Path dabs=new Path();
        dabs.moveTo(x-29,y-18);
        dabs.cubicTo(x-26,y-22,x-22,y-25,x-19,y-26);
        dabs.moveTo(x-24,y+23);
        dabs.cubicTo(x-18,y+28,x-12,y+30,x-6,y+31);
        dabs.moveTo(x+28,y-18);
        dabs.cubicTo(x+33,y-12,x+36,y-6,x+36,y-1);
        c.drawPath(dabs,p);

        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
        c.restore();
    }

    private void drawTear(Canvas c,Paint p,Calendar today){
        c.save(); c.rotate(8,60,50);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); p.setColor(0xFF111315); c.drawOval(34,2,44,42,p); c.drawOval(80,2,90,42,p);
        p.setStyle(Paint.Style.FILL); p.setShadowLayer(5,3,5,0xAA000000); p.setColor(0xFF050607); c.drawRoundRect(10,26,112,116,5,5,p); p.clearShadowLayer();
        p.setShader(new LinearGradient(0,26,0,116,new int[]{0xFFFFFFFF,0xFFF3F3F3,0xFFD7D7D7},null,Shader.TileMode.CLAMP)); c.drawRoundRect(8,22,108,110,4,4,p); p.setShader(null);
        Path red=new Path(); red.moveTo(8,22); red.lineTo(110,25); red.lineTo(101,59); red.lineTo(0,53); red.close();
        p.setShader(new LinearGradient(0,22,0,60,new int[]{0xFFE92A2F,0xFFC91820,0xFF981018},null,Shader.TileMode.CLAMP)); c.drawPath(red,p); p.setShader(null);
        p.setColor(Color.WHITE); p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD)); p.setTextSize(15); p.setTextAlign(Paint.Align.CENTER);
        String[] m={"ЯНВ","ФЕВ","МАР","АПР","МАЙ","ИЮН","ИЮЛ","АВГ","СЕН","ОКТ","НОЯ","ДЕК"}; c.drawText(m[today.get(Calendar.MONTH)],54,48,p);
        p.setColor(Color.BLACK); p.setTextSize(43); c.drawText(Integer.toString(today.get(Calendar.DAY_OF_MONTH)),58,100,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(0xFFE8E8E8); c.drawArc(35,1,43,39,180,180,false,p); c.drawArc(81,1,89,39,180,180,false,p); p.setStyle(Paint.Style.FILL);
        c.restore();
    }
}
