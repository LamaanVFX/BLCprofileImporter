package blcimport;
import java.util.*;

/** Generic source-rectangle layout. No profile names, fingerprints or screen-specific targets. */
final class CounterLayout {
 static final double ALIGN=4.0, GAP=14.0;
 static final class Node {
  final String id; final Map<String,Object> box; final double[] r; final double aw,ah; double[] xy; Link link; int state;
  Node(String id,Map<String,Object> b,double w,double h,double[] measured){this.id=id;box=b;r=Converter.sourceRect(b,w,h);aw=measured!=null&&measured[0]>1?measured[0]:r[2];ah=measured!=null&&measured[1]>1?measured[1]:r[3];xy=place(b,w,h,aw,ah);}
 }
 static final class Link {
  final Node parent;final boolean vertical;final int sign;final double align,offset,gap,score;
  Link(Node p,boolean v,int s,double a,double o,double g,double score){parent=p;vertical=v;sign=s;align=a;offset=o;gap=g;this.score=score;}
 }
 static int pinned(Map<String,Object> b,double[] r,double w,double h,boolean x){
  double start=r[x?0:1],size=r[x?2:3],total=x?w:h;
  if(size>0&&size<total){if(start<=.0001*total)return 0;if(start+size>=total-.0001*total)return 2;}
  String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);return Converter.axis(q,x,Converter.num(b.get(x?"xPosition":"yPosition"),.5));
 }
 static String growth(Map<String,Object> b,double w,double h){double[] r=Converter.sourceRect(b,w,h);String[][] names={{"TopLeft","Top","TopRight"},{"Left","Center","Right"},{"BottomLeft","Bottom","BottomRight"}};return names[pinned(b,r,w,h,false)][pinned(b,r,w,h,true)];}
 static double[] place(Map<String,Object> b,double w,double h,double aw,double ah){
  double[] r=Converter.sourceRect(b,w,h);if(r[2]<=0||r[3]<=0)return Converter.absolute(b,w,h,aw,ah);
  return new double[]{Converter.clamp(r[0]+pinned(b,r,w,h,true)*.5*(r[2]-aw),0,Math.max(0,w-aw)),Converter.clamp(r[1]+pinned(b,r,w,h,false)*.5*(r[3]-ah),0,Math.max(0,h-ah))};
 }
 // Align any nearby, non-overlapping rectangles, not just named counters. Direction is
 // toward the closest screen edge, so bottom/right stacks grow inward. A link is made
 // only when the export itself demonstrates both adjacency and edge/centre alignment.
 static Link relation(Node child,Node p,boolean vertical,double w,double h){
  int i=vertical?1:0,j=1-i;double len=vertical?h:w;
  if(child.r[i+2]<=0||p.r[i+2]<=0||child.r[j+2]<=0||p.r[j+2]<=0)return null;
  double cm=child.r[i]+child.r[i+2]/2,pm=p.r[i]+p.r[i+2]/2;
  int sign=cm>pm?1:-1;if(cm==pm)return null;
  double mid=(cm+pm)/2;
  if(sign>0&&mid>len/2||sign<0&&mid<=len/2)return null;
  double gap=sign>0?child.r[i]-(p.r[i]+p.r[i+2]):p.r[i]-(child.r[i]+child.r[i+2]);
  double gTol=GAP*len/(vertical?1080:1920),aTol=ALIGN*(vertical?w/1920:h/1080);
  if(gap<-.001||gap>gTol)return null;
  double best=Double.POSITIVE_INFINITY,align=0,offset=0;
  // Prefer centres when the two rectangles are centred, otherwise preserve the closest edge.
  for(double a:new double[]{.5,0,1}){double diff=child.r[j]+a*child.r[j+2]-p.r[j]-a*p.r[j+2];if(Math.abs(diff)<best-1e-7){best=Math.abs(diff);align=a;offset=diff;}}
  if(best>aTol)return null;
  return new Link(p,vertical,sign,align,offset,Math.max(0,gap),gap/Math.max(.001,gTol)+best/Math.max(.001,aTol));
 }
 static double[] resolve(Node n,double w,double h){
  if(n.state==2)return n.xy;if(n.state==1){n.link=null;return n.xy;}n.state=1;
  Link l=n.link;if(l!=null&&l.parent.state!=1){double[] p=resolve(l.parent,w,h);double pw=l.parent.aw,ph=l.parent.ah;
   if(l.vertical){n.xy[0]=p[0]+l.align*(pw-n.aw)+l.offset;n.xy[1]=l.sign>0?p[1]+ph+l.gap:p[1]-n.ah-l.gap;}
   else{n.xy[0]=l.sign>0?p[0]+pw+l.gap:p[0]-n.aw-l.gap;n.xy[1]=p[1]+l.align*(ph-n.ah)+l.offset;}
  }
  n.xy[0]=Converter.clamp(n.xy[0],0,Math.max(0,w-n.aw));n.xy[1]=Converter.clamp(n.xy[1],0,Math.max(0,h-n.ah));n.state=2;return n.xy;
 }
 static Map<String,double[]> plan(Map<String,Object> expected,Map<String,double[]> measures,double w,double h,double hotbarX,double hotbarW){
  Map<String,Node> nodes=new LinkedHashMap<>();double physical=0;
  for(Map.Entry<String,Object> e:expected.entrySet()){Map<String,Object> v=Converter.obj(e.getValue()),b=Converter.sub(v,"__blcBox");if(Converter.bool(v.get("__hotbar"),false)&&e.getKey().equals("vanillahud-hotbar.json"))physical=Converter.num(v.get("__physicalScale"),0);if(HudPositionGuard.usable(b)&&!Converter.bool(v.get("hidden"),false)){Node node=new Node(e.getKey(),b,w,h,measures.get(e.getKey()));if(HudPositionGuard.fits(node.aw,node.ah,w,h))nodes.put(e.getKey(),node);}}
  // Preserve actual proximity to the source hotbar, only when the source box really is
  // beside it. No assumption that a particular mod is normally near the hotbar.
  Set<String> beside=new HashSet<>();
  if(physical>0&&hotbarW>1)for(Node n:nodes.values()){
   double sw=Converter.num(n.box.get("screenWidth"),1920),sh=Converter.num(n.box.get("screenHeight"),1080);
   double srcW=182*physical*w/Math.max(1,sw),srcH=22*physical*h/Math.max(1,sh),left=(w-srcW)/2,right=left+srcW;
   if(n.r[1]+n.r[3]<h-srcH-4*h/1080||n.r[1]>h)continue;
   double gapL=left-n.r[0]-n.r[2],gapR=n.r[0]-right,tol=Converter.bool(n.box.get("__sourceLogicalGrid"),false)?48*w/Math.max(1,sw):24*w/1920;
   if(gapL>=-.001&&gapL<=tol){n.xy[0]=hotbarX-n.aw-Math.max(0,gapL);beside.add(n.id);}
   else if(gapR>=-.001&&gapR<=tol){n.xy[0]=hotbarX+hotbarW+Math.max(0,gapR);beside.add(n.id);}
  }
  for(Node n:nodes.values())if(!beside.contains(n.id))for(Node p:nodes.values())if(p!=n)for(boolean vertical:new boolean[]{true,false}){Link l=relation(n,p,vertical,w,h);if(l!=null&&(n.link==null||l.score<n.link.score-1e-7))n.link=l;}
  Map<String,double[]> result=new LinkedHashMap<>();for(Node n:nodes.values())result.put(n.id,resolve(n,w,h));
  // Explicit repair metadata is generated from geometry, never a profile name. Apply after
  // the general adjacency solver so a stale neighbour cannot undo the intended correction.
  if(hotbarW>1)for(Node n:nodes.values()){
   double side=Converter.num(n.box.get("__repairHotbarSide"),0),gap=Converter.num(n.box.get("__repairGap"),0)*w;
   if(side!=0){n.xy[0]=Converter.clamp(side<0?hotbarX-n.aw-gap:hotbarX+hotbarW+gap,0,Math.max(0,w-n.aw));}
   if(Converter.bool(n.box.get("__repairAboveHotbar"),false)||Converter.num(n.box.get("__repairAboveHotbar"),0)>0){n.xy[0]=Converter.clamp(hotbarX+(hotbarW-n.aw)/2,0,Math.max(0,w-n.aw));n.xy[1]=Converter.clamp(h-hotbarW*44/182-n.ah,0,Math.max(0,h-n.ah));}
  }
  for(Node n:nodes.values()){
   String parent=Converter.num(n.box.get("__repairStackBelowKeys"),0)>0?"keystrokes":Converter.num(n.box.get("__repairStackBelowFps"),0)>0?"fps":"";
   if(parent.isEmpty())continue;
   for(Node p:nodes.values())if(parent.equals(Converter.str(p.box.get("identifier"),""))){
    n.xy[0]=Converter.clamp(parent.equals("fps")?p.xy[0]+(p.aw-n.aw)/2:p.xy[0]+p.aw-n.aw,0,Math.max(0,w-n.aw));
    n.xy[1]=Converter.clamp(p.xy[1]+p.ah+Converter.num(n.box.get("__repairGapY"),0)*h,0,Math.max(0,h-n.ah));break;
   }
  }
  return result;
 }
}
