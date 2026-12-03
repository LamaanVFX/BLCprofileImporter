package blcimport;
import java.util.*;import java.nio.file.*;
public final class PotionColorTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static Map<String,Object> color(boolean on,int r,int g,int b,int a){return RefinementTest.color(on,r,g,b,a);}
 static void rgba(Map<String,Object> h,String k,int r,int g,int b,int a){RefinementTest.rgba(h,k,r,g,b,a);}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("potion-colors");
  try{
   Converter c=new Converter(new Converter.Profile(Converter.map(),"synthetic"),root);
   Map<String,Object> h=c.newHud(Converter.EH+"potion.PotionEffectsHud"),m=Converter.map("enabled",true,"potionTextColor",color(true,-1,-1,-1,-1),"timeTextColor",color(true,-1,-86,-86,-1),"blinkingEnabled",Converter.map("value",false));
   h.put("overrides",Arrays.asList("Slowness","Beneficial Effects"));h.put("beneficial",Converter.map("iconEnabled",true,"overriddenOptions",Arrays.asList("nameColor")));
   m.put("potionEffectSettingsList",Arrays.asList(Converter.map("effectId",1,"nameColor",color(true,12,34,56,-128),"timerColor",color(false,0,0,0,0)),Converter.map("effectId",2,"nameColor",color(false,1,2,3,4),"timerColor",color(true,-86,-86,-1,-1))));
   c.potionSettings(h,m);Map<String,Object> g=Converter.sub(h,"global"),speed=Converter.sub(h,"speed"),slow=Converter.sub(h,"slowness");
   rgba(g,"nameColor",255,255,255,255);rgba(g,"durationColor",255,170,170,255);rgba(speed,"nameColor",12,34,56,128);rgba(slow,"durationColor",170,170,255,255);
   check(h.get("overrides").equals(Arrays.asList("Speed","Slowness")),"effect titles");check(speed.get("overriddenOptions").equals(Arrays.asList("nameColor")),"name override");check(slow.get("overriddenOptions").equals(Arrays.asList("durationColor")),"timer override");check(Converter.arr(Converter.sub(h,"beneficial").get("overriddenOptions")).isEmpty(),"stale scope");check(Boolean.FALSE.equals(g.get("durationBlink")),"blink false");
   m.put("potionEffectSettingsList",Collections.emptyList());c.potionSettings(h,m);check(Converter.arr(h.get("overrides")).isEmpty(),"override reset");rgba(speed,"nameColor",255,255,255,255);
   for(String p:args){Converter.Profile source=Converter.load(Paths.get(p));Converter profile=new Converter(source,root);Map<String,Object> dest=profile.newHud(Converter.EH+"potion.PotionEffectsHud"),blc=profile.m("potionStatus");profile.potionSettings(dest,blc);int nc=profile.argb(blc.get("potionTextColor"),-1),tc=profile.argb(blc.get("timeTextColor"),-1);check(profile.poly(nc).equals(Converter.sub(dest,"global").get("nameColor")),p+" name color");check(profile.poly(tc).equals(Converter.sub(dest,"global").get("durationColor")),p+" timer color");System.out.printf("%s: name #%08X, timer #%08X%n",Paths.get(p).getFileName(),nc,tc);}
   System.out.println("Potion regression passed: missing global scope, signed RGBA, independent per-effect overrides, stale overrides reset, "+args.length+" ZIP fixtures.");
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root)){for(Path p:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
 }
}
