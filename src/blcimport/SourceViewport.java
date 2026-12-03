package blcimport;
import java.util.*;

/** Detect source coordinates independently of target monitor or profile name.
 * Badlion exports can store anchor offsets on a smaller lattice than box sizes.
 * A canvas is supported by its per-box metadata, anchor lattice and sibling geometry. */
final class SourceViewport {
    final double width,height,logicalW,logicalH;
    final int scale,matched,samples;
    private SourceViewport(double w,double h,int s,int hit,int count){width=w;height=h;scale=s;logicalW=Math.ceil(w/s);logicalH=Math.ceil(h/s);matched=hit;samples=count;}
    private static boolean usable(Map<String,Object> b){return b.containsKey("xPosition")&&b.containsKey("yPosition")&&Converter.num(b.get("width"),0)>0&&Converter.num(b.get("height"),0)>0;}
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
    private static final class Evidence {
        final Canvas canvas;final int scale;final int hits,n,key;final double err;final int contradictions;
        Evidence(Canvas c,int s,List<Map<String,Object>> boxes,Converter conv){
            canvas=c;scale=s;int count=0,ok=0,bad=0;double e=0;
            for(Map<String,Object> b:boxes){
                if(!usable(b))continue;
                String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
                for(boolean horizontal:new boolean[]{true,false}){
                    double v=Converter.num(b.get(horizontal?"xPosition":"yPosition"),.5);
                    double full=horizontal?c.w:c.h,grid=Math.ceil(full/s);
                    if(informative(v)){double a=error(v,grid);count++;e+=a;if(a<.025)ok++;}
                    if(!q.isEmpty()){
                        double a=Converter.axis(q,horizontal,v)*.5;
                        double decoded=a+(v-a)*grid/full;
                        // A normalized anchor in an opposing third is evidence that
                        // the offset is local, rather than a whole-screen coordinate.
                        if(Math.abs(decoded-a)>.36)bad++;
                    }
                }
            }
            hits=ok;n=count;err=e;contradictions=bad;key=keySpacingEvidence(conv,c.w,s);
        }
        double ratio(){return n==0?0:hits/(double)n;}
        double score(int total){
            // Metadata prior prevents stale lastDisplay fields from winning merely
            // because a larger grid is an integer multiple of the true grid.
            double prior=total==0?0:canvas.boxes/(double)total;
            return ratio()*8+(n==0?0:1-err/n)*.6+prior*1.6+(canvas.display?.1:0)
                +(key>0?4:key<0?-5:0)-Math.min(2,contradictions*.15);
        }
    }
    static SourceViewport detect(Converter c){
        List<Canvas> canvases=new ArrayList<>();
        double dw=Converter.num(c.d.get("lastDisplayWidth"),0),dh=Converter.num(c.d.get("lastDisplayHeight"),0);
        add(canvases,dw,dh,true);
        int total=0;List<Map<String,Object>> boxes=new ArrayList<>(c.boxes.values());
        for(Map<String,Object> b:boxes){double w=Converter.num(b.get("screenWidth"),0),h=Converter.num(b.get("screenHeight"),0);if(w>=320&&h>=240&&w<=16384&&h<=16384){add(canvases,w,h,false);total++;}}
        if(canvases.isEmpty())return null;
        Evidence best=null,bestPhysical=null;double bestScore=-1e9,physicalScore=-1e9;
        for(Canvas canvas:canvases){
            Evidence physical=new Evidence(canvas,1,boxes,c);
            double ps=physical.score(total);if(ps>physicalScore){physicalScore=ps;bestPhysical=physical;}
            for(int s=2;s<=6;s++){
                Evidence ev=new Evidence(canvas,s,boxes,c);
                // A physical sibling gap is direct contradictory evidence. For
                // other profiles use either actual sibling geometry, a distinctly
                // better lattice, or a sector/lattice agreement (even at 1080p).
                if(ev.key<0||ev.n<4)continue;
                boolean strong=ev.key>0&&ev.ratio()>=.55;
                boolean better=ev.ratio()>=.78&&ev.hits-physical.hits>=Math.max(2,ev.n*.05);
                boolean sector=s==3&&ev.ratio()>=.60&&physical.contradictions>=2&&ev.ratio()>=physical.ratio()-.12;
                // When a complete 3-sector lattice fits but coordinates happen to
                // lie on a finer physical lattice too, prefer it only with evidence.
                boolean nativeLattice=s==3&&ev.n>=8&&ev.ratio()>=.80&&canvas.boxes>0&&
                    ev.ratio()>=physical.ratio()-.06&&boxes.stream().anyMatch(b->"box".equals(b.get("type"))||"grouped".equals(b.get("type")));
                if(!strong&&!better&&!sector&&!nativeLattice)continue;
                double score=ev.score(total)+(s==3?.35:0)+(sector?.9:0)+(nativeLattice?.9:0);
                if(score>bestScore){best=ev;bestScore=score;}
            }
        }
        if(best==null||bestScore<physicalScore-.15)return bestPhysical==null?null:new SourceViewport(bestPhysical.canvas.w,bestPhysical.canvas.h,1,bestPhysical.hits,bestPhysical.n);
        return new SourceViewport(best.canvas.w,best.canvas.h,best.scale,best.hits,best.n);
    }
    // Standalone sibling geometry is an independent unit test: the stored delta
    // between adjacent keys should be close to their width in the same units.
    private static int keySpacingEvidence(Converter c,double w,int scale){
        List<Map<String,Object>> row=new ArrayList<>();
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
    private static int axisScale(double v,double extent,int s){
        if(s<=1||!informative(v))return s;
        double local=error(v,Math.ceil(extent/s)),physical=error(v,extent);
        return physical<.015&&local>.12?1:s;
    }
    Map<String,Object> normalize(Map<String,Object> original){
        if(!original.containsKey("xPosition")||!original.containsKey("yPosition"))return original;
        Map<String,Object> b=new LinkedHashMap<>(original);
        double x=Converter.num(b.get("xPosition"),.5),y=Converter.num(b.get("yPosition"),.5);
        double bw=Converter.num(b.get("screenWidth"),0),bh=Converter.num(b.get("screenHeight"),0);
        double sw=width,sh=height;int s=scale;
        // Boxes can retain a different coordinate lattice even in the same export.
        // Switch to their own source dimensions only on clear independent evidence,
        // not simply because their metadata is stale.
        if(bw>=320&&bh>=240&&(!match(bw,width)||!match(bh,height))){
            double localErr=0,globalErr=0;int n=0;
            for(boolean h:new boolean[]{true,false}){
                double v=h?x:y;if(!informative(v))continue;n++;
                localErr+=error(v,Math.ceil((h?bw:bh)/scale));
                globalErr+=error(v,h?logicalW:logicalH);
            }
            if(n>0&&localErr<.025*n&&globalErr>.09*n){sw=bw;sh=bh;}
            else if(scale==1){sw=bw;sh=bh;}
        }
        String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
        double ax=Converter.axis(q,true,x)*.5,ay=Converter.axis(q,false,y)*.5;
        // The two axes may have been saved by different layout revisions.
        // A sample exactly on the physical lattice but distinctly off the local
        // one is decoded physically. On ambiguous samples keep the inferred grid.
        int sx=axisScale(x,sw,s),sy=axisScale(y,sh,s);
        b.put("__rawX",x);b.put("__rawY",y);
        b.put("xPosition",ax+(x-ax)*Math.ceil(sw/sx)/sw);b.put("yPosition",ay+(y-ay)*Math.ceil(sh/sy)/sh);
        b.put("__sourceGridX",sx);b.put("__sourceGridY",sy);
        b.put("screenWidth",sw);b.put("screenHeight",sh);
        if(s>1)b.put("__sourceLogicalGrid",true);
        b.put("__sourceGridScale",s);
        return b;
    }
    void apply(Converter c){
        for(Map.Entry<String,Map<String,Object>> e:c.boxes.entrySet())e.setValue(normalize(e.getValue()));
        c.report.add("Source viewport: "+(int)width+"x"+(int)height+" framebuffer, "+(int)logicalW+"x"+(int)logicalH+" anchor grid (GUI "+scale+", "+matched+"/"+samples+" coordinate samples); mixed box lattices checked independently.");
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
