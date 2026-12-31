package com.egkonovalov.htcsenseclock;
import org.junit.Test;
import static org.junit.Assert.*;
public class Sense4WeatherProviderTest {
 @Test public void usesSense4TwentyMinuteFreshnessWithoutOneHourFloor() {
  assertEquals(20,Sense4WeatherProvider.normalizeUpdateIntervalMinutes(0));
  assertEquals(15,Sense4WeatherProvider.normalizeUpdateIntervalMinutes(15));
  assertEquals(30,Sense4WeatherProvider.normalizeUpdateIntervalMinutes(30));
  assertEquals(60,Sense4WeatherProvider.normalizeUpdateIntervalMinutes(60));
  assertEquals(240,Sense4WeatherProvider.normalizeUpdateIntervalMinutes(240));
  assertEquals(1440,Sense4WeatherProvider.normalizeUpdateIntervalMinutes(9999));
 }
 @Test public void translatesSense4WmoCodesIntoRussianConditions() {
  assertEquals("Небольшой дождь",Sense4WeatherProvider.condition(null,61,true));
  assertEquals("Гроза с градом",Sense4WeatherProvider.condition(null,99,false));
 }
}
