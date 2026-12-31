package it.cov.core;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import static it.cov.core.Show.*;

/** Last completed pass wins inside its time window. Older recordings remain intact. */
public final class Takes {
    public record Part(String key,boolean sheep,double from,double until){
        public int guest(){return key.startsWith("guest")?Integer.parseInt(key.substring(5))-1:-1;}
        public boolean boat(){return from==37;}
        public boolean food(){return sheep&&from<THRONE&&until>=THRONE;}
        public boolean seat(){return sheep&&until>THRONE;}
        public boolean party(){return sheep&&until==END;}
        public boolean includes(double t){return from<=t&&t<until;}
    }
    public static final List<Part> parts=all();
    private static List<Part> all(){
        List<Part> result=new ArrayList<>(List.of(
        new Part("full",true,37,END),new Part("land",true,46.32,END),
        new Part("boat",true,37,46.32),new Part("approach",true,46.32,109.2),
        new Part("walk",true,46.32,60),new Part("signs",true,60,109.2),
        new Part("glitch",false,109.2,121),new Part("sheep",true,109.2,121),
        new Part("cookie",true,121,THRONE),new Part("throne",true,THRONE,156.2),
        new Part("finale",true,THRONE,END),new Part("party",true,156.2,END),new Part("bow",false,129,147),
        new Part("author",false,109.2,END),
        new Part("sheep_boat",true,37,THRONE),new Part("sheep_land",true,46.32,THRONE),
        new Part("sheep_signs",true,60,THRONE),new Part("sheep_promise",true,109.2,THRONE),
        new Part("sheep_cookie",true,123.4,THRONE),
        new Part("glitch_promise",false,109.2,THRONE),new Part("glitch_cookie",false,123.4,THRONE),
        new Part("glitch_throne",false,THRONE,END)));
        for(int i=1;i<=85;i++)result.add(new Part("guest"+i,false,133.7,END));
        return List.copyOf(result);
    }
    public static Part find(String k){return parts.stream().filter(p->p.key.equals(k)).findFirst().orElseThrow();}
    public final Pace pace=new Pace();
    record Pass(Part part,Pace timing,long when,Track motion,Track angles,List<Track> props){}
    final List<Pass> tracks=new ArrayList<>();
    // Older continuous Glitch passes included a run across the room after the cut.
    // Hold the first standing mark on the carpet in memory, leaving the source file untouched.
    private static void carpet(Track track){
        double[][] rows=track.keys;
        int first=0;
        while(first<rows.length&&rows[first][0]<THRONE)first++;
        if(first>=rows.length||Math.hypot(rows[first][1],rows[first][3]+32.5)<8)return;
        int mark=first;
        while(mark<rows.length&&rows[mark][0]<143){
            var v=rows[mark];
            if(Math.abs(v[1])<2&&v[3]<-28&&v[3]>-37&&v[7]==0&&v[8]<.01)break;
            mark++;
        }
        if(mark==rows.length||rows[mark][0]>=143)return;
        for(int i=first;i<mark;i++){
            var row=rows[i];
            System.arraycopy(rows[mark],1,row,1,row.length-1);
            row[8]=0;
            if(row.length>21)row[19]=0;
        }
    }
    public Takes(Path dir)throws IOException{this(dir,1);}
    public Takes(Path dir,int strength)throws IOException{
        for(var part:parts){
            Path file=dir.resolve("takes").resolve(part.key+".csv");
            if(!Files.isRegularFile(file))continue;
            String header; Pace timing;
            try(var in=Files.newBufferedReader(file)){header=in.readLine();timing=Pace.parse(in.readLine());}
            boolean extended=header!=null&&header.contains(",seat,");
            Track motion=extended?new Track(file,header.contains(",swing,")?21:18,4,5,16):new Track(file,9,4,5);
            if(part.key().equals("author"))carpet(motion);
            if(extended&&part.food()&&part.seat()){
                // The first sample still contains the pre-teleport look until the server replies.
                var rows=motion.keys;
                for(int j=1;j+1<rows.length;j++){
                    var row=rows[j];
                    if(row[0]<THRONE||row[10]!=1)continue;
                    if(rows[j+1][10]==1&&Math.abs(Math.IEEEremainder(row[5]-rows[j+1][5],360))>45){
                        row[5]=rows[j+1][5];row[6]=rows[j+1][6];
                    }
                    break;
                }
            }
            List<Track> props=new ArrayList<>();
            if(extended){
                String id=header.substring(header.indexOf('#')+1);
                if(!id.matches("[0-9a-f-]{36}"))throw new IOException("Invalid take ID");
                for(int i=0;i<80;i++){
                    Path prop=file.resolveSibling(id+"-"+i+".item");
                    if(!Files.isRegularFile(prop))break;
                    props.add(new Track(prop,3));
                }
            }
            tracks.add(new Pass(part,timing,Files.getLastModifiedTime(file).toMillis(),motion,Gaze.filter(motion,strength,part.sheep),props));
        }
        tracks.sort(Comparator.comparingLong(Pass::when).reversed());
        for(int i=0;i<5;i++){
            for(var pass:tracks){
                var role=pass.part;
                if(!role.sheep()||!(role.food()||role.party()))continue;
                if((role.from()<=Pace.cues[i]||i==0&&role.from()==60)&&role.until()>=Pace.cues[i+1]){
                    if(i==0)pace.signsLead=pass.timing.signsLead;
                    double seconds=pass.timing.duration(i);
                    // The old cue was shown before the crowd had even entered.
                    if(i==3&&pass.timing.legacy&&seconds<18.5)seconds=156.2-THRONE;
                    pace.set(i,seconds);break;
                }
            }
        }
    }
    private Pass at(boolean sheep,double t){
        for(var p:tracks)if(p.part.guest()<0&&p.part.sheep==sheep&&p.part.includes(t))return p;
        return null;
    }
    public boolean recorded(boolean sheep,double t){return at(sheep,t)!=null;}
    public Actor guest(int n,double t,Actor fallback){
        for(var p:tracks)if(p.part.guest()==n&&p.part.includes(t))return pose(p,t,fallback);
        return fallback;
    }
    public Actor apply(boolean sheep,double t,Actor fallback){
        Pass pass=at(sheep,t);
        if(pass==null)return fallback;
        return pose(pass,t,fallback);
    }
    private Actor pose(Pass pass,double t,Actor fallback){
        // Avoid interpolating across the teleport even if a take starts between ticks.
        double sample=t;
        if((pass.part.food()&&pass.part.seat())||pass.part.key().equals("author")){
            if(t>=THRONE&&t<156.2&&pass.timing.legacy&&pass.timing.duration(3)<18.5){
                double length=pass.timing.duration(3);
                double extra=pace.duration(3)-length;
                // Preserve both ends of a short take and hold the gaze between them.
                double hold=length*.5;
                double elapsed=pace.real(t)-pace.real(THRONE);
                double recorded=elapsed<=hold?elapsed:Math.max(hold,elapsed-extra);
                sample=THRONE+recorded*(156.2-THRONE)/length;
            }
            var keys=pass.motion.keys;
            int lo=0,hi=keys.length;
            while(lo<hi){int mid=(lo+hi)>>>1;if(keys[mid][0]<THRONE)lo=mid+1;else hi=mid;}
            if(t<THRONE&&lo>0)sample=Math.min(t,keys[lo-1][0]);
            if(t>=THRONE&&lo<keys.length)sample=Math.max(sample,keys[lo][0]);
        }
        double[] v=pass.motion.motionAt(sample);
        if(pass.angles!=null){
            double[] orient=pass.angles.at(sample);
            if(!(v.length>10&&v[10]>.5&&t<Show.THRONE))v[4]=orient[1];
            v[5]=orient[2];v[6]=orient[3];
        }
        if(pass.part.sheep()&&t>=156.2&&Math.abs(v[3]+41.43)<.05&&Math.abs(v[1])<.05&&v[8]<.05)
            v[4]=v[5]-Math.clamp(Math.IEEEremainder(v[5],360),-35,35);
        return new Actor(fallback.name(),v[1],v[2],v[3],v[4],v[5],v[6],v[7]>.5,v.length>10&&v[10]>.5,
            v[8],v[9],v.length>10&&v[11]>.5,v.length>10?(int)Math.round(v[12]):0,
            v.length>21?(float)v[19]:0,v.length>21&&v[20]>.5,v.length>21&&v[21]>.5);
    }
    public double[] hull(double t){
        Pass pass=at(true,Math.min(t,46.31999));
        if(pass==null||!pass.part.boat())return null;
        double[] v=pass.motion.linear(Math.min(t,46.31999));
        return new double[]{t,v[13],v[14],v[15],v[16],v[17],v[18]};
    }
    public List<Prop> props(double t){
        Pass pass=at(true,t);
        if(pass==null||(!pass.part.food()&&!pass.part.party()))return null;
        var out=new ArrayList<Prop>();
        for(var track:pass.props){
            double start=track.keys[0][0];
            if(t<start||t>=track.keys[track.keys.length-1][0]+.05)continue;
            double[] v=track.linear(t);
            out.add(new Prop(v[1],v[2],v[3],t-start));
        }
        return out;
    }
}
