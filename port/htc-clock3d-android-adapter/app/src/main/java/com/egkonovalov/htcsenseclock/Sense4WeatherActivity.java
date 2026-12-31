package com.egkonovalov.htcsenseclock;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Native detailed forecast screen driven exclusively by the embedded Sense4 cache. */
public final class Sense4WeatherActivity extends Activity {
    private LinearLayout content,forecastContent;
    private TextView status;
    private static final int REQ_LOCATION=81;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED
                &&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) {
            status.setText("Для прогноза разрешите доступ к местоположению.");
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},REQ_LOCATION);
        } else showForecast(true);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grants) {
        super.onRequestPermissionsResult(requestCode,permissions,grants);
        if(requestCode==REQ_LOCATION)showForecast(true);
    }
    private void buildUi() {
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(20),dp(20),dp(32)); content.setBackgroundColor(Color.rgb(23,29,38));
        scroll.addView(content); setContentView(scroll);
        TextView title=text("ПОГОДА",24,true); content.addView(title);
        status=text("Загрузка прогноза…",14,false); LinearLayout.LayoutParams statusParams=new LinearLayout.LayoutParams(-1,-2); statusParams.topMargin=dp(10); content.addView(status,statusParams);
        Button refresh=new Button(this); refresh.setText("Обновить"); content.addView(refresh);
        refresh.setOnClickListener(v->Sense4WeatherProvider.refreshNow(this,s->showForecast(false)));
        Button units=new Button(this); units.setText("°C / °F"); content.addView(units);
        forecastContent=new LinearLayout(this); forecastContent.setOrientation(LinearLayout.VERTICAL); content.addView(forecastContent);
        units.setOnClickListener(v->{android.content.SharedPreferences p=getSharedPreferences("weather_settings",0);
            p.edit().putBoolean("fahrenheit",!p.getBoolean("fahrenheit",false)).apply(); showForecast(false);});
    }
    private void showForecast(boolean request) {
        forecastContent.removeAllViews();
        Sense4Forecast f=Sense4WeatherProvider.cachedForecast(this);
        if(f==null) {
            status.setText("Нет сохранённого прогноза. Выполняется запрос…");
            if(request)Sense4WeatherProvider.refreshOnOpen(this,s->showForecast(false));
            return;
        }
        int i=f.todayIndex(); boolean fahrenheit=getSharedPreferences("weather_settings",0).getBoolean("fahrenheit",false);
        status.setText(Sense4WeatherProvider.city(this)+" · обновлено "+new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(f.fetchedAt)));
        add(text(Sense4WeatherProvider.degree(Sense4WeatherProvider.round(f.temperature),fahrenheit),56,true),8);
        add(text(Sense4WeatherProvider.condition(this,f.wmo,f.day),22,true),2);
        if(i<f.highs.length&&i<f.lows.length)add(text("В "+Sense4WeatherProvider.degree(Sense4WeatherProvider.round(f.highs[i]),fahrenheit)
                +"   Н "+Sense4WeatherProvider.degree(Sense4WeatherProvider.round(f.lows[i]),fahrenheit),18,false),8);
        add(text("СЕЙЧАС",16,true),20);
        add(text("Ощущается как "+Sense4WeatherProvider.degree(Sense4WeatherProvider.round(f.feelsLike),fahrenheit)
                +"\nВлажность: "+(f.humidity<0?"—":f.humidity+"%")
                +"\nВетер: "+(Double.isNaN(f.windKmh)?"—":Math.round(f.windKmh)+" км/ч")
                +"\nВидимость: "+(Double.isNaN(f.visibilityM)?"—":String.format(Locale.getDefault(),"%.1f км",f.visibilityM/1000.0))
                +"\nВосход: "+safe(f.sunrise,i)+"   Закат: "+safe(f.sunset,i),16,false),8);
        add(text("ПО ЧАСАМ",16,true),20);
        int start=Math.max(0,f.currentHourIndex());
        for(int n=start;n<Math.min(f.hourTimes.length,start+12);n++) {
            String time=f.hourTimes[n].length()>=16?f.hourTimes[n].substring(11,16):f.hourTimes[n];
            add(text(time+"     "+Sense4WeatherProvider.degree(Sense4WeatherProvider.round(f.hourTemps[n]),fahrenheit)
                    +"     "+Sense4WeatherProvider.condition(this,f.hourWmo[n],f.hourDay[n])
                    +(f.hourPrecip[n]>=0?" · "+f.hourPrecip[n]+"%":"") ,15,false),5);
        }
        add(text("ПРОГНОЗ НА 6 ДНЕЙ",16,true),20);
        for(int n=i;n<f.dates.length;n++) {
            String day=new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(java.sql.Date.valueOf(f.dates[n]));
            add(text(day+"     "+Sense4WeatherProvider.condition(this,f.dailyWmo[n],true)
                    +"     ↑ "+Sense4WeatherProvider.degree(Sense4WeatherProvider.round(f.highs[n]),fahrenheit)
                    +"  ↓ "+Sense4WeatherProvider.degree(Sense4WeatherProvider.round(f.lows[n]),fahrenheit)
                    +(f.dailyPrecip[n]>=0?" · "+f.dailyPrecip[n]+"%":""),15,false),7);
        }
    }
    private String safe(String[] a,int i){return i>=0&&i<a.length&&a[i].length()>=16?a[i].substring(11,16):"—";}
    private void add(View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);forecastContent.addView(v,p);}
    private TextView text(String s,int size,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextColor(Color.WHITE);v.setTextSize(size);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
