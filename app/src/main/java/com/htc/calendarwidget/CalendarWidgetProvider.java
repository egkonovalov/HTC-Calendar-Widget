package com.htc.calendarwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class CalendarWidgetProvider extends AppWidgetProvider {
    private static final int W=513, H=761;
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id: ids) update(c,m,id);
    }
    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c,i);
        if (Intent.ACTION_DATE_CHANGED.equals(i.getAction()) || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) {
            AppWidgetManager m=AppWidgetManager.getInstance(c);
            for(int id:m.getAppWidgetIds(new ComponentName(c,CalendarWidgetProvider.class))) update(c,m,id);
        }
    }
    private void update(Context c, AppWidgetManager m, int id) {
        Bitmap b=draw(Calendar.getInstance());
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_placeholder);
        v.setImageViewBitmap(R.id.calendar_image,b);
        Intent in=new Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/"+System.currentTimeMillis()));
        in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi=PendingIntent.getActivity(c,id,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.calendar_image,pi);
        m.updateAppWidget(id,v);
        b.recycle();
    }
    private Bitmap draw(Calendar now) {
        Bitmap b=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        // Semi-transparent glass body: wallpaper remains visible through every calendar cell.
        p.setColor(0x9A101820);
        c.drawRoundRect(3,36,510,748,17,17,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f); p.setColor(0x887E8994);
        c.drawRoundRect(3,36,510,748,17,17,p); p.setStyle(Paint.Style.FILL);
        // Header and weekday strips are translucent too.
        p.setColor(0xB52B3036); c.drawRoundRect(4,37,509,121,15,15,p);
        p.setColor(0xC9000000); c.drawRect(4,120,509,154,p);
        p.setColor(0x667D8994); p.setStrokeWidth(1);
        c.drawLine(4,120,509,120,p); c.drawLine(4,154,509,154,p);
        // Russian month heading.
        String[] months={"янв.","февр.","мар.","апр.","мая","июня","июля","авг.","сент.","окт.","нояб.","дек."};
        p.setColor(Color.WHITE); p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        p.setTextSize(39); p.setTextAlign(Paint.Align.LEFT); p.setShadowLayer(1.5f,0,1,0xAA000000);
        c.drawText(months[now.get(Calendar.MONTH)]+" "+now.get(Calendar.YEAR)+" г.",158,91,p);
        p.clearShadowLayer();
        // Weekday row, Sunday first.
        String[] weekdays={"ВС","ПН","ВТ","СР","ЧТ","ПТ","СБ"};
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL)); p.setTextSize(22);
        for(int col=0;col<7;col++) c.drawText(weekdays[col],40.5f+col*72.8f,145,p);
        // Thin glass grid.
        final float top=155f, rowH=97.5f, left=4f, colW=72.14f;
        p.setColor(0x287F9AAE);
        for(int r=0;r<6;r++) for(int col=0;col<7;col++)
            c.drawRect(left+col*colW,top+r*rowH,left+(col+1)*colW,top+(r+1)*rowH,p);
        p.setColor(0x667F8992); p.setStrokeWidth(1.15f);
        for(int col=1;col<7;col++) c.drawLine(left+col*colW,top,left+col*colW,top+6*rowH,p);
        for(int r=1;r<6;r++) c.drawLine(left,top+r*rowH,509,top+r*rowH,p);
        // Calendar dates.
        Calendar first=(Calendar)now.clone();
        first.set(Calendar.DAY_OF_MONTH,1);
        first.add(Calendar.DAY_OF_MONTH,-(first.get(Calendar.DAY_OF_WEEK)-Calendar.SUNDAY));
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(40);
        p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        for(int k=0;k<42;k++) {
            Calendar d=(Calendar)first.clone(); d.add(Calendar.DAY_OF_MONTH,k);
            int col=k%7,row=k/7; float x=40.5f+col*72.8f, y=top+row*rowH+rowH*0.60f;
            boolean inMonth=d.get(Calendar.MONTH)==now.get(Calendar.MONTH);
            boolean today=d.get(Calendar.YEAR)==now.get(Calendar.YEAR) && d.get(Calendar.DAY_OF_YEAR)==now.get(Calendar.DAY_OF_YEAR);
            if(today) drawToday(c,x,y,p);
            p.setColor(inMonth?0xFFF4F5F6:0xFFADB4BC);
            p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
            c.drawText(Integer.toString(d.get(Calendar.DAY_OF_MONTH)),x,y+13,p);
        }
        // Tear-off calendar sheet: angled paper, folded red month strip, metal rings and depth.
        drawTearOff(c,now,p);
        // Subtle lower bevel.
        p.setShader(new LinearGradient(0,738,0,750,0x00000000,0xAA05080B,Shader.TileMode.CLAMP));
        c.drawRoundRect(4,736,509,750,8,8,p); p.setShader(null);
        return b;
    }
    private void drawToday(Canvas c,float x,float y,Paint p) {
        RectF r=new RectF(x-30,y-42,x+30,y+42);
        p.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,0xFF858585,0xFF050505,Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL); c.drawRoundRect(r,9,9,p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xFFB8B8B8); c.drawRoundRect(r,9,9,p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x557FFFFFF); c.drawLine(r.left+5,r.top+3,r.right-5,r.top+3,p);
    }
    private void drawTearOff(Canvas c,Calendar now,Paint p) {
        c.save(); c.rotate(-11,57,56);
        // Metal hanging loops behind the page.
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5);
        p.setShader(new LinearGradient(0,0,0,34,0xFF25282C,0xFFE2E5E8,Shader.TileMode.CLAMP));
        c.drawOval(28,1,43,39,p); c.drawOval(78,1,93,39,p); p.setShader(null);
        p.setStrokeWidth(1.2f); p.setColor(0xFF17191C); c.drawOval(28,1,43,39,p); c.drawOval(78,1,93,39,p);
        p.setStyle(Paint.Style.FILL);
        // Drop shadow under the paper.
        p.setShadowLayer(5,2,5,0xCC000000); p.setColor(0xFF08090A);
        c.drawRoundRect(10,22,107,125,5,5,p); p.clearShadowLayer();
        // White paper with a soft lower gradient.
        p.setShader(new LinearGradient(0,34,0,125,0xFFFFFFFF,0xFFD7D9DC,Shader.TileMode.CLAMP));
        c.drawRoundRect(8,17,103,119,5,5,p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0xFF777B80);
        c.drawRoundRect(8,17,103,119,5,5,p); p.setStyle(Paint.Style.FILL);
        // Red angled top flap.
        Path red=new Path(); red.moveTo(8,17); red.lineTo(103,17); red.lineTo(96,51); red.lineTo(5,48); red.close();
        p.setShader(new LinearGradient(0,16,0,50,0xFFE12B30,0xFF9D1018,Shader.TileMode.CLAMP));
        c.drawPath(red,p); p.setShader(null);
        p.setColor(0xFF700B10); p.setStrokeWidth(1); c.drawLine(8,48,96,51,p);
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD)); p.setTextSize(17);
        String[] m={"ЯНВ.","ФЕВ.","МАР.","АПР.","МАЙ.","ИЮН.","ИЮЛ.","АВГ.","СЕН.","ОКТ.","НОЯ.","ДЕК."};
        c.drawText(m[now.get(Calendar.MONTH)],54,41,p);
        p.setColor(Color.BLACK); p.setTextSize(48); p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),55,101,p);
        // Tiny highlights on the binding rings.
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f); p.setColor(0xFFE5E8EA);
        c.drawArc(30,2,41,37,185,170,false,p); c.drawArc(80,2,91,37,185,170,false,p);
        p.setStyle(Paint.Style.FILL); c.restore();
    }
}