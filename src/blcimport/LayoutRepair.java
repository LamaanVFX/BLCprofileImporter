package blcimport;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Conservative generic repair for mixed-coordinate, genuinely aligned stacks.
 * No named layout targets, fixed screen positions or automatic hotbar relocation.
 * Exact mode skips inference; decoded coordinates remain the source of truth. */
final class LayoutRepair {
 static final Path POLICY=Paths.get("blc-import","layout-mode-v3.txt");
 static boolean enabledAtRuntime(){
  try{Files.createDirectories(POLICY.getParent());
   if(!Files.exists(POLICY))Files.write(POLICY,Arrays.asList("repair","# repair = resolve ambiguous aligned overlaps; exact = decoded BLC coordinates only"),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
   for(String s:Files.readAllLines(POLICY,StandardCharsets.UTF_8)){s=s.trim();if(!s.isEmpty()&&!s.startsWith("#"))return !s.equalsIgnoreCase("exact");}
  }catch(Exception e){System.err.println("[BLC Importer] Layout policy unavailable: "+e);}
  return true;
 }
 // Mapping is only used to exclude disabled/unmapped boxes from collision tests.
 static final String[][] MAPPED={{"fps","showFPS"},{"cps","showCPS"},{"tps","showTps"},{"ping","showPing"},{"reach display","reachDisplay"},{"coordinates","coordinates"},{"potion status","potionStatus"},{"keystrokes","keyStroke"},{"togglesprint","toggleSprint"},{"scoreboard","scoreboard"},{"boss bar","bossBar"},{"bedwars upgrade display","bedwarsDisplayMod"},{"armor status","armorStatus"},{"direction","showDirection"},{"saturation","saturation"},{"combo counter","comboCounter"},{"memory","memoryDisplay"},{"pack display","resourcePackDisplay"},{"server address","serverAddress"},{"clock","clock"},{"speedometer","speedometer"},{"item counter","itemCounter"},{"item tracker","itemTracker"},{"mousekey-tracker","mouse"},{"uptime","uptime"}};
 static final class R{
  final String id;final Map<String,Object> b;final double[] r;
  R(String id,Map<String,Object> b){this.id=id;this.b=b;r=Converter.sourceRect(b,1920,1080);}
  double edge(int i,double a){return r[i]+r[i+2]*a;}
 }
 static void apply(Converter c){
  List<R> active=new ArrayList<>();
  for(String[] pair:MAPPED){Map<String,Object>b=c.boxes.get(pair[0]);if(b!=null&&HudPositionGuard.usable(b)&&c.enabled(c.m(pair[1]))&&Converter.bool(b.get("__sourceLogicalGrid"),false)&&b.containsKey("__rawX")&&b.containsKey("__rawY")){
    R r=new R(pair[0],b);if(r.r[2]>0&&r.r[3]>0)active.add(r);
  }}
  // If two decoded rectangles overlap along one axis, but are very closely
  // aligned on the other, check the original whole-screen offsets. A compact,
  // non-overlapping arrangement in those offsets is independent evidence of a
  // mixed-axis export. Preserve the leading rectangle and the demonstrated gap.
  // Never infer an intended location from a widget's name or from an unrelated
  // hotbar. Unresolvable overlaps stay exactly as exported.
  Set<String> changed=new HashSet<>();
  for(int axis=0;axis<2;axis++){
   final int a=axis,j=1-a;List<R> sorted=new ArrayList<>(active);sorted.sort(Comparator.comparingDouble(r->r.r[a]));
   for(int i=1;i<sorted.size();i++){
    R child=sorted.get(i);if(changed.contains(child.id))continue;
    R best=null;double bestGap=Double.POSITIVE_INFINITY;
    for(int k=0;k<i;k++){
     R p=sorted.get(k);
     if(!Objects.equals(p.b.get("quadrant"),child.b.get("quadrant")))continue;
     String grid=a==0?"__sourceGridX":"__sourceGridY";
     if(Converter.num(p.b.get(grid),1)<=1||Converter.num(child.b.get(grid),1)<=1)continue;
     double advance=child.r[a]-p.r[a],overlap=p.r[a]+p.r[a+2]-child.r[a];
     if(advance<1||overlap<1)continue;
     double aligned=Math.min(Math.abs(child.edge(j,0)-p.edge(j,0)),Math.min(Math.abs(child.edge(j,.5)-p.edge(j,.5)),Math.abs(child.edge(j,1)-p.edge(j,1))));
     if(aligned>4)continue;
     String raw=a==0?"__rawX":"__rawY";double total=a==0?1920:1080;
     double u=Converter.num(p.b.get(raw),0),v=Converter.num(child.b.get(raw),0);
     double anchor=Converter.axis(Converter.str(p.b.get("quadrant"),""),a==0,u)*.5;
     double rawGap=(v-u)*total-anchor*(child.r[a+2]-p.r[a+2])-p.r[a+2];
     if(rawGap<-.25||rawGap>Math.min(p.r[a+2],child.r[a+2])*.6)continue;
     if(rawGap<bestGap){best=p;bestGap=Math.max(0,rawGap);}
    }
    if(best!=null){
     double total=a==0?1920:1080,newStart=best.r[a]+best.r[a+2]+bestGap;
     if(newStart+child.r[a+2]>total+.01)continue;
     double anchor=Converter.axis(Converter.str(child.b.get("quadrant"),""),a==0,child.r[a]/total)*.5;
     Map<String,Object> b=new LinkedHashMap<>(child.b);b.put(a==0?"xPosition":"yPosition",(newStart+anchor*child.r[a+2])/total);
     child.r[a]=newStart;c.boxes.put(child.id,b);changed.add(child.id);
     c.report.add(String.format(Locale.ROOT,"LAYOUT REPAIR %s: mixed-axis aligned stack after %s, demonstrated gap %.2f at 1920x1080",child.id,best.id,bestGap));
    }
   }
  }
 }
}
