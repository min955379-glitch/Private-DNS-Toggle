package com.ibrahim.privatednstoggle;
import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
/** Local-only last-run log for the Copy debug report button. Never sent. */
public final class DebugLog {
 private DebugLog(){}
 public static synchronized void start(Context c,String what){
  Prefs.get(c).edit().putString(Prefs.KEY_DEBUG_LOG,"").putString(Prefs.KEY_DEBUG_DUMP,"").apply();
  add(c,"start "+what);
 }
 public static synchronized void add(Context c,String msg){
  String old=Prefs.get(c).getString(Prefs.KEY_DEBUG_LOG,"");
  String t=new SimpleDateFormat("HH:mm:ss.SSS",Locale.ROOT).format(new Date());
  String next=old+t+" "+msg+"\n";
  if(next.length()>12000) next=next.substring(next.length()-12000);
  Prefs.get(c).edit().putString(Prefs.KEY_DEBUG_LOG,next).apply();
 }
 public static void dump(Context c,String dump){
  if(dump.length()>20000) dump=dump.substring(0,20000);
  Prefs.get(c).edit().putString(Prefs.KEY_DEBUG_DUMP,dump).apply();
 }
 public static String report(Context c){
  return "Private DNS Toggle debug report\nVersion: "+versionName(c)
   +"\nReal state: "+DnsController.statusText(c,DnsController.readState(c))
   +"\nAccessibility setting on: "+DnsController.isAccessibilityOn(c)
   +"\nAccessibility running: "+DnsAccessibilityService.isConnected()
   +"\n\nLast run log:\n"+Prefs.get(c).getString(Prefs.KEY_DEBUG_LOG,"(empty)")
   +"\nLast Settings screen structure:\n"+Prefs.get(c).getString(Prefs.KEY_DEBUG_DUMP,"(empty)");
 }
 private static String versionName(Context c){
  try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}
  catch(Exception e){return "?";}
 }
 /** Pure helper: hint text is not a typed value. */
 public static boolean hostTextMatches(String text,String hint,String host){
  if(text==null||host==null) return false;
  String t=text.trim();
  if(hint!=null && t.equalsIgnoreCase(hint.trim()) && !t.equalsIgnoreCase(host.trim())) return false;
  return t.equalsIgnoreCase(host.trim());
 }
}
