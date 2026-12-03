package blcimport;
import java.util.*;

/** Detect source coordinates independently of target monitor or profile name.
 * Badlion exports can store anchor offsets on a smaller lattice than box sizes.
 * A canvas is supported by its per-box metadata, anchor lattice and sibling geometry. */
final class SourceViewport {
    final double width,height,logicalW,logicalH;
    final int scale,matched,samples;
    private SourceViewport(double w,double h,int s,int hit,int count){width=w;height=h;scale=s;logicalW=Math.ceil(w/s);logicalH=Math.ceil(h/s);matched=hit;samples=count;}
    private static boolean usable(Map<String,Object> b){return validCoordinate(b.get("xPosition"))&&validCoordinate(b.get("yPosition"))&&Converter.num(b.get("width"),0)>0&&Converter.num(b.get("height"),0)>0;}
    private static boolean validCoordinate(Object raw){Object v=Converter.value(raw);return v instanceof Number&&Double.isFinite(((Number)v).doubleValue());}
    private static boolean informative(double v){return v>0&&v<1&&Math.abs(v-.5)>1e-5;}
    private static double error(double v,double grid){return Math.abs(v*grid-Math.rint(v*grid));}
    private static boolean match(double a,double b){return Math.abs(a-b)<=3;}
    private static final class Canvas {
        final double w,h;int boxes;boolean display;
        Canvas(double w,double h){this.w=w;this.h=h;}
    }
    private static void add(List<Canvas> cs,double w,double h,boolean display){
        if(w<320||h<240||w>16384||h>16384)return;
        for(Canvas x:cs)if(match(x.w,w)&&match(x.h,h)){if(display)x.display=true;else x.boxes++;return;}
        Canvas x=new Canvas(w,h);x.display=display;x.boxes=display?0:1;cs.add(x);
    }
    /** All candidates use the same physical canvas and an explicit coordinate model.
     * A finer integer lattice necessarily contains many coarser lattices. Lattice
     * membership alone is not sufficient evidence of quadrant-local offsets. */
    private static final class Evidence {
        final Canvas canvas;final int scale,hits,n,key;final double err,clip,overlap;
        Evidence(Canvas c,int s,List<Map<String,Object>> boxes,Converter conv){
            canvas=c;scale=s;int count=0,ok=0;double e=0;
            for(Map<String,Object> b:boxes)if(usable(b))for(boolean x:new boolean[]{true,false}){
                double v=Converter.num(b.get(x?"xPosition":"yPosition"),.5);
                if(informative(v)){double a=error(v,Math.ceil((x?c.w:c.h)/s));count++;e+=a;if(a<.025)ok++;}
            }
            hits=ok;n=count;err=e;key=keySpacingEvidence(conv,c.w,s);
            List<double[]> rects=new ArrayList<>();double clipped=0,collisions=0;
            for(Map<String,Object> b:layoutBoxes(conv)){
                double[] r=unclamped(b,c.w,c.h,s);
                clipped+=clipping(r,c.w,c.h);
                for(double[] p:rects)collisions+=intersection(r,p);
                rects.add(r);
            }
            clip=clipped;overlap=collisions;
        }
        double ratio(){return n==0?0:hits/(double)n;}
        double score(){
            // Use actual display metadata, rather than allowing stale box metadata
            // to win merely because more boxes were last edited at that resolution.
            // Overlap/clipping are evidence only: they never relocate a HUD.
            return ratio()*4+(n==0?0:1-err/n)*.35
                +(canvas.display?2:0)+(key>0?8:key<0?-8:0)
                -clip*7-overlap*5+(scale==1?.18:0);
        }
    }
    static boolean validCanvas(double w,double h){return w>=320&&h>=240&&w<=16384&&h<=16384;}
    // Enabled boxes are the only ones whose rectangles describe a visible layout.
    // Nested children are already represented by their group, so do not count
    // them as collisions. All names here are format identifiers, not layout targets.
    static List<Map<String,Object>> layoutBoxes(Converter c){
        Set<String> disabled=new HashSet<>(),enabledKeys=new HashSet<>();
        for(String[] p:LayoutRepair.MAPPED)if(!c.enabled(c.m(p[1])))disabled.add(p[0]);
        for(Object o:Converter.arr(c.m("keyStroke").get("childMods"))){
            Map<String,Object> b=Converter.obj(o);
            if(Converter.bool(b.get("enabled"),true))enabledKeys.add("keystrokekey-"+Converter.str(b.get("keyName"),"").toLowerCase(Locale.ROOT)+"-"+(int)Converter.num(b.get("id"),-1));
        }
        Set<String> children=new HashSet<>();
        for(Map<String,Object> b:c.boxes.values())for(Object o:Converter.arr(b.get("boxes")))children.add(Converter.str(Converter.obj(o).get("identifier"),"").toLowerCase(Locale.ROOT));
        List<Map<String,Object>> active=new ArrayList<>();
        for(Map.Entry<String,Map<String,Object>> entry:c.boxes.entrySet()){
            String id=entry.getKey();Map<String,Object> b=entry.getValue();
            if(!usable(b)||disabled.contains(id)||children.contains(id))continue;
            if(id.startsWith("keystrokekey-")&&(!c.enabled(c.m("keyStroke"))||c.boxes.containsKey("keystrokes")||!enabledKeys.isEmpty()&&!enabledKeys.contains(id)))continue;
            active.add(b);
        }
        // A sparse synthetic or older export may not include master settings.
        // Keep unknown box identifiers as evidence; never infer disabled widgets.
        return active;
    }
    static double coordinate(double v,double anchor,double extent,int scale){
        return anchor+(v-anchor)*Math.ceil(extent/scale)/extent;
    }
    static double[] unclamped(Map<String,Object> b,double w,double h,int s){
        double x=Converter.num(b.get("xPosition"),.5),y=Converter.num(b.get("yPosition"),.5);
        String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
        double ax=Converter.axis(q,true,x)*.5,ay=Converter.axis(q,false,y)*.5;
        double bw=Converter.num(b.get("width"),0),bh=Converter.num(b.get("height"),0);
        return new double[]{coordinate(x,ax,w,s)*w-ax*bw,coordinate(y,ay,h,s)*h-ay*bh,bw,bh};
    }
    static double clipping(double[] r,double w,double h){
        double area=r[2]*r[3];if(area<=0)return 0;
        double inside=Math.max(0,Math.min(w,r[0]+r[2])-Math.max(0,r[0]))*Math.max(0,Math.min(h,r[1]+r[3])-Math.max(0,r[1]));
        return Math.max(0,1-inside/area);
    }
    static double intersection(double[] a,double[] b){
        double area=Math.min(a[2]*a[3],b[2]*b[3]);if(area<=0)return 0;
        double hit=Math.max(0,Math.min(a[0]+a[2],b[0]+b[2])-Math.max(a[0],b[0]))*Math.max(0,Math.min(a[1]+a[3],b[1]+b[3])-Math.max(a[1],b[1]));
        // Ignore slight outline/padding contact.
        return Math.max(0,hit/area-.05);
    }
    static SourceViewport detect(Converter c){
        List<Canvas> canvases=new ArrayList<>();
        double dw=Converter.num(c.d.get("lastDisplayWidth"),0),dh=Converter.num(c.d.get("lastDisplayHeight"),0);
        add(canvases,dw,dh,true);
        List<Map<String,Object>> boxes=new ArrayList<>(c.boxes.values());
        for(Map<String,Object> b:boxes)add(canvases,Converter.num(b.get("screenWidth"),0),Converter.num(b.get("screenHeight"),0),false);
        if(canvases.isEmpty())return null;
        Evidence best=null,second=null;double bestScore=-Double.MAX_VALUE,secondScore=-Double.MAX_VALUE;
        for(Canvas canvas:canvases){
            // When the source declares a valid framebuffer, use it consistently.
            if(validCanvas(dw,dh)&&!canvas.display)continue;
            Evidence direct=new Evidence(canvas,1,boxes,c);
            for(int s=1;s<=6;s++){
                Evidence ev=s==1?direct:new Evidence(canvas,s,boxes,c);
                if(s!=1){
                    if(ev.key<0)continue;
                    boolean lattice=ev.n>=4&&ev.ratio()>=.65&&ev.ratio()>direct.ratio()+.08;
                    boolean geometry=ev.clip+ev.overlap+.12<direct.clip+direct.overlap;
                    if(ev.key<=0&&!lattice&&!geometry)continue;
                }
                double score=ev.score()+(!canvas.display?Math.min(1,canvas.boxes/(double)Math.max(1,boxes.size())):0);
                if(score>bestScore){second=best;secondScore=bestScore;best=ev;bestScore=score;}
                else if(score>secondScore){second=ev;secondScore=score;}
            }
        }
        if(best==null)return null;
        // Explicit override is optional and independent of profile name/resolution.
        // It is useful for genuinely ambiguous legacy exports that omit unit metadata.
        int forced=0;
        try{String v=System.getProperty("blcimport.sourceGrid","auto").trim();if(!v.equalsIgnoreCase("auto"))forced=Integer.parseInt(v);}catch(RuntimeException ignored){}
        if(forced>=1&&forced<=6)best=new Evidence(best.canvas,forced,boxes,c);
        c.report.add(String.format(Locale.ROOT,"Source model: grid=%d score=%.3f clipping=%.3f overlap=%.3f keyEvidence=%d%s",best.scale,best.score(),best.clip,best.overlap,best.key,
            second==null?"":String.format(Locale.ROOT,"; runner-up grid=%d score=%.3f",second.scale,secondScore)));
        if(forced==0&&second!=null&&second.scale!=best.scale&&bestScore-secondScore<.5)c.report.add("AMBIGUOUS SOURCE GRID: coordinate encodings are indistinguishable from saved metadata; automatic result is not guaranteed. Optional JVM override: -Dblcimport.sourceGrid=1 (normalized) or 2..6 (quadrant-local).");
        return new SourceViewport(best.canvas.w,best.canvas.h,best.scale,best.hits,best.n);
    }
    // Standalone sibling geometry is an independent unit test: the stored delta
    // between adjacent keys should be close to their width in the same units.
    private static int keySpacingEvidence(Converter c,double w,int scale){
        List<Map<String,Object>> row=new ArrayList<>();
        if(c.m("keyStroke").containsKey("enabled")&&!c.enabled(c.m("keyStroke")))return 0;
        for(Map.Entry<String,Map<String,Object>> e:c.boxes.entrySet())if(e.getKey().matches("keystrokekey-[asd]-[0-9]+"))row.add(e.getValue());
        row.sort(Comparator.comparingDouble(b->Converter.num(b.get("xPosition"),0)));
        int local=0,physical=0;
        for(int i=1;i<row.size();i++){
            Map<String,Object> a=row.get(i-1),b=row.get(i);
            if(!Objects.equals(a.get("quadrant"),b.get("quadrant"))||Math.abs(Converter.num(a.get("yPosition"),0)-Converter.num(b.get("yPosition"),0))>.001)continue;
            double width=(Converter.num(a.get("width"),0)+Converter.num(b.get("width"),0))/2;
            if(width<=1)continue;
            double delta=Converter.num(b.get("xPosition"),0)-Converter.num(a.get("xPosition"),0),l=delta*Math.ceil(w/scale)/width,p=delta*w/width;
            if(scale==1){if(p>=.85&&p<=1.5)physical++;continue;}
            if(l>=.85&&l<=1.5&&p>=1.7)local++;
            if(p>=.85&&p<=1.5&&l<.8)physical++;
        }
        return scale==1?(physical>0?1:0):Integer.compare(local,physical);
    }
    Map<String,Object> normalize(Map<String,Object> original){
        Map<String,Object> b=new LinkedHashMap<>(original);
        if(!validCoordinate(b.get("xPosition"))||!validCoordinate(b.get("yPosition"))){b.remove("xPosition");b.remove("yPosition");return b;}
        double x=Converter.num(b.get("xPosition"),.5),y=Converter.num(b.get("yPosition"),.5);
        double bw=Converter.num(b.get("screenWidth"),0),bh=Converter.num(b.get("screenHeight"),0);
        double sw=width,sh=height;
        // Do not pick an independent grid for each axis. With mixed metadata,
        // only a two-axis lattice advantage can establish an alternate canvas.
        // A single sample landing on an integer pixel is not evidence.
        if(validCanvas(bw,bh)&&(!match(bw,width)||!match(bh,height))){
            double oldX=error(x,logicalW),oldY=error(y,logicalH);
            double newX=error(x,Math.ceil(bw/scale)),newY=error(y,Math.ceil(bh/scale));
            if(scale>1&&informative(x)&&informative(y)&&newX<.025&&newY<.025&&oldX>.10&&oldY>.10){sw=bw;sh=bh;}
        }
        int selected=scale;
        // Some exports have a few boxes saved in a different coordinate encoding.
        // Switch the entire rectangle only on independent integer-lattice evidence;
        // one coordinate or a matching HUD identifier is never enough.
        if(System.getProperty("blcimport.sourceGrid","auto").equalsIgnoreCase("auto")&&informative(x)&&informative(y)){
            double dx=error(x,sw),dy=error(y,sh),lx=error(x,Math.ceil(sw/scale)),ly=error(y,Math.ceil(sh/scale));
            if(scale>1&&dx<.025&&dy<.025&&lx+ly>.30&&clipping(unclamped(b,sw,sh,1),sw,sh)<.10)selected=1;
            else if(scale==1&&dx+dy>.30){
                int matchScale=0;
                for(int candidate=2;candidate<=6;candidate++)if(error(x,Math.ceil(sw/candidate))<.025&&error(y,Math.ceil(sh/candidate))<.025&&clipping(unclamped(b,sw,sh,candidate),sw,sh)<.10){if(matchScale!=0){matchScale=0;break;}matchScale=candidate;}
                if(matchScale>0)selected=matchScale;
            }
        }
        String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
        double ax=Converter.axis(q,true,x)*.5,ay=Converter.axis(q,false,y)*.5;
        b.put("__rawX",x);b.put("__rawY",y);
        b.put("xPosition",coordinate(x,ax,sw,selected));b.put("yPosition",coordinate(y,ay,sh,selected));
        b.put("__sourceGridX",selected);b.put("__sourceGridY",selected);
        b.put("screenWidth",sw);b.put("screenHeight",sh);
        if(selected>1)b.put("__sourceLogicalGrid",true);else b.remove("__sourceLogicalGrid");
        b.put("__sourceGridScale",selected);
        return b;
    }
    void apply(Converter c){
        for(Map.Entry<String,Map<String,Object>> e:c.boxes.entrySet()){
            Map<String,Object> raw=e.getValue(), decoded=normalize(raw);e.setValue(decoded);
            if(!decoded.containsKey("xPosition")||!decoded.containsKey("yPosition"))continue;
            double[] r=Converter.sourceRect(decoded,width,height);
            c.report.add(String.format(Locale.ROOT,"Decoded %s: raw=(%.8f,%.8f), grid=%d, rect=(%.2f,%.2f,%.2f,%.2f)",e.getKey(),Converter.num(raw.get("xPosition"),0),Converter.num(raw.get("yPosition"),0),(int)Converter.num(decoded.get("__sourceGridScale"),scale),r[0],r[1],r[2],r[3]));
        }
        c.report.add("Source viewport: "+(int)width+"x"+(int)height+" framebuffer, "+(int)logicalW+"x"+(int)logicalH+" anchor grid (GUI "+scale+", "+matched+"/"+samples+" coordinate samples); coordinate model selected from lattice, visible bounds and sibling geometry.");
        // BLC can store keystrokes as individual boxes instead of a grouped box.
        // Rebuild the group's bounds from enabled children in the normalized canvas.
        if(!c.boxes.containsKey("keystrokes")){
            Set<String> active=new LinkedHashSet<>();
            for(Object raw:Converter.arr(c.m("keyStroke").get("childMods"))){Map<String,Object> child=Converter.obj(raw);if(Converter.bool(child.get("enabled"),true))active.add("keystrokekey-"+Converter.str(child.get("keyName"),"").toLowerCase(Locale.ROOT)+"-"+(int)Converter.num(child.get("id"),-1));}
            Map<String,double[]> rects=new LinkedHashMap<>();double left=Double.POSITIVE_INFINITY,top=left,right=Double.NEGATIVE_INFINITY,bottom=right;String q="";
            for(String key:active){Map<String,Object> b=c.boxes.get(key);if(b==null)continue;double[] r=Converter.sourceRect(b,width,height);if(r[2]<=0||r[3]<=0)continue;rects.put(key,r);left=Math.min(left,r[0]);top=Math.min(top,r[1]);right=Math.max(right,r[0]+r[2]);bottom=Math.max(bottom,r[1]+r[3]);if(q.isEmpty())q=Converter.str(b.get("quadrant"),"");}
            if(!rects.isEmpty()&&right>left&&bottom>top){
                double gw=right-left,gh=bottom-top;List<Object> children=new ArrayList<>();
                for(Map.Entry<String,double[]> e:rects.entrySet()){double[] r=e.getValue();children.add(Converter.map("identifier",e.getKey(),"xPos",(r[0]-left)/gw,"yPos",(r[1]-top)/gh,"widthPercent",r[2]/gw,"heightPercent",r[3]/gh));}
                if(q.isEmpty())q="TOP_LEFT";int ax=Converter.axis(q,true,left/width),ay=Converter.axis(q,false,top/height);
                c.boxes.put("keystrokes",Converter.map("identifier","keystrokes","quadrant",q,"xPosition",(left+ax*.5*gw)/width,"yPosition",(top+ay*.5*gh)/height,"screenWidth",width,"screenHeight",height,"width",gw,"height",gh,"boxes",children,"__sourceLogicalGrid",scale>1));
                c.report.add(String.format(Locale.ROOT,"Reconstructed keystrokes from %d individually positioned enabled keys: %.2fx%.2f px at (%.2f, %.2f).",rects.size(),gw,gh,left,top));
            }
        }
    }
}
