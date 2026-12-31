package com.egkonovalov.htcsenseclock;
import org.junit.Test;
import static org.junit.Assert.*;
public class Sense4HtcWeatherSceneMapTest {
 @Test public void followsSense4WmoToAccuweatherSceneMapping() {
  assertEquals(1,Sense4HtcWeatherSceneMap.iconId(0,true));
  assertEquals(33,Sense4HtcWeatherSceneMap.iconId(0,false));
  assertEquals(12,Sense4HtcWeatherSceneMap.iconId(61,true));
  assertEquals(39,Sense4HtcWeatherSceneMap.iconId(61,false));
  assertEquals(18,Sense4HtcWeatherSceneMap.iconId(65,true));
  assertEquals(40,Sense4HtcWeatherSceneMap.iconId(65,false));
  assertEquals(16,Sense4HtcWeatherSceneMap.iconId(99,true));
  assertEquals("weather_m_11.m10",Sense4HtcWeatherSceneMap.sceneAssetName(45,true));
 }
}
