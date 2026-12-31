package it.cov.core;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.lang.Math.*;

/** All outputs are functions of show time. Coordinates relative to the shaft, Y absolute. */
public final class Show {
    public static final int X=-27568, Z=13572;
    public static final double END=163, THRONE=128.5, JUMP=156.5, LAND=45.75;
    public static final Map<String,Double> scenes=Map.of("spawn",0d,"boat",39d,"drop",42d,"signs",60d,
        "promise",109d,"cookie",123.4,"throne",THRONE,"bow",139d,"face",147d,"party",156d);
    public record View(double x,double y,double z,float yaw,float pitch,float fov,int black){}
    public record Actor(String name,double x,double y,double z,double body,double head,double pitch,
                        boolean crouch,boolean seated,double walk,double phase,boolean cookie,int use,float swing,boolean offhand,boolean leftArm){}
    public record Guest(String name,double x,double y,double z,double start,double bow,double yaw,double pitch){}
    public record Prop(double x,double y,double z,double age){}
    public final Takes takes;
    private final List<Track> filmed=new ArrayList<>();
    private Track bridge;
    public final Track camera,sheep,glitch,boat;
    public final List<Guest> guests=new ArrayList<>();
    public final boolean partyTeleport;
    public Show(Path dir) throws IOException {
        this(dir,1);
    }
    public Show(Path dir,int strength) throws IOException {
        this(dir,strength,List.of(),List.of());
    }
    /** Snapshot of connected participants, in seat assignment order. Studio has no remote players. */
    public Show(Path dir,int strength,Collection<String> participants,Collection<Crowd.Spot> ice) throws IOException {
        takes=new Takes(dir,strength);
        Path folder=dir.resolve("cameras");
        if(Files.isDirectory(folder))try(var files=Files.list(folder)){
            for(Path path:files.filter(f->f.toString().endsWith(".csv"))
                .sorted(Comparator.comparingLong((Path f)->f.toFile().lastModified()).reversed()).toList()){
                Track clip=new Track(path,6,4);
                filmed.add(clip);
                if(path.getFileName().toString().equals("raccordo.csv"))bridge=clip;
            }
        }
        camera=new Track(dir.resolve("camera.csv"),7);
        sheep=new Track(dir.resolve("sheep.csv"),6,4,5);
        glitch=new Track(dir.resolve("glitch.csv"),6,4,5);
        boat=new Track(dir.resolve("boat.csv"),6,4);
        var p=new Properties();
        try(var in=Files.newBufferedReader(dir.resolve("show.properties"))){ p.load(in); }
        partyTeleport=Boolean.parseBoolean(p.getProperty("partyTeleport","false"));
        var vips=Arrays.stream(p.getProperty("vip","").split(",")).map(String::strip).filter(s->!s.isEmpty()).toList();
        if(vips.size()>10 || vips.stream().anyMatch(s->!s.matches("[a-zA-Z0-9_]{1,16}"))) throw new IOException("VIP (max 10)");
        var cast=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        cast.add("Sheepflub6");
        cast.add("GlitchTM");
        for(String name:vips)if(!cast.add(name))throw new IOException("Ruolo duplicato: "+name);
        var crowd=new ArrayList<String>();
        for(String name:participants){
            if(name==null||!name.matches("[a-zA-Z0-9_]{1,16}"))throw new IOException("Nome giocatore non valido");
            if(cast.add(name))crowd.add(name);
        }
        crowd.sort(String.CASE_INSENSITIVE_ORDER);
        var layout=Crowd.layout(ice,crowd.size());
        int count=layout.size();
        double bowCue=141.65;
        // The recorded head dip is the cue for the guests, even after a timing change.
        for(double t=139;t<151;t+=.025){
            if(!takes.recorded(false,t))continue;
            var lead=author(t);
            if(lead.crouch()&&lead.pitch()>=38){
                bowCue=max(bowCue,ceremony(t)+.45);
                break;
            }
        }
        var seats=Files.readAllLines(dir.resolve("star.csv"));
        // Shuffle entrances only. Actor indices and positions must stay stable across replays.
        int extras=max(0,vips.size()-2);
        var order=new ArrayList<Integer>();
        for(int i=0;i<count+extras;i++)order.add(i);
        Collections.shuffle(order,new Random(4257L));
        for(int i=0;i<10+count;i++){
            boolean vip=i<10;
            if(vip&&i>=vips.size())continue;
            // Keep the recorded gestures and timing, cycling them for large TAB lists.
            int row=vip?i:10+(i-10)%(seats.size()-11);
            var seat=Arrays.stream(seats.get(row+1).split(",")).mapToDouble(Double::parseDouble).toArray();
            double x=seat[0],z=seat[1],delay=seat[4];
            if(!vip){
                var spot=layout.get(i-10);
                x=spot.x();z=spot.z();
            }
            boolean lead=i<2;
            int slot=vip?i-2:extras+i-10;
            double start=lead?133.74+.19*i:135.87+3.25*(order.get(slot)+.9*delay)/order.size();
            double bow=lead?bowCue:bowCue+.39+.033*hypot(x,z+14)+delay;
            guests.add(new Guest(vip?vips.get(i):crowd.get(i-10),x,vip?seat[5]:-61,z,start,bow,seat[2],seat[3]));
        }
    }
    public static double ease(double a,double b,double t){
        double u=clamp((t-a)/(b-a),0,1);return u*u*(3-2*u);
    }
    public boolean directing;
    public int cameraFilter;
    private double[] filmedAt(Track track,double t){
        double[] a=track.at(t);
        if(cameraFilter==0)return a;
        double now=takes.pace.real(t);
        double radius=min(cameraFilter==1?.18:.40,min(now-takes.pace.real(track.keys[0][0]),
            takes.pace.real(track.keys[track.keys.length-1][0])-now));
        if(radius<.001)return a;
        double sum=1;
        for(int i=1;i<=12;i++){
            double dt=radius*i/12;
            double[] before=track.at(takes.pace.script(now-dt)),after=track.at(takes.pace.script(now+dt));
            double w=exp(-3.125*i*i/144.);
            for(int j=1;j<=5;j++)a[j]+=w*(before[j]+after[j]);
            sum+=2*w;
        }
        for(int j=1;j<=5;j++)a[j]/=sum;
        return a;
    }
    public double ceremony(double t){return directing?t:takes.pace.ceremony(t);}
    /** Continue at the last frame of an adjoining shot unless a shot already covers this cue. */
    public View cameraStart(double t){
        for(Track track:filmed){
            double[] last=track.keys[track.keys.length-1];
            if(t<track.keys[0][0]||t>last[0])continue;
            if(t<last[0])return view(t);
            return new View(last[1],last[2],last[3],(float)last[4],(float)last[5],(float)last[6],0);
        }
        return view(t);
    }
    public View view(double t){
        for(Track track:filmed){
            if(t<track.keys[0][0]||t>=track.keys[track.keys.length-1][0])continue;
            double[] v=filmedAt(track,t);
            // The filter tapers to zero at a clip boundary. Blend into the moving,
            // filtered take before the splice so its velocity carries through.
            double end=track.keys[track.keys.length-1][0];
            if(track==bridge&&t>end-.14){
                for(Track next:filmed){
                    if(next.keys[0][0]>t||next.keys[next.keys.length-1][0]<=end)continue;
                    double[] dest=filmedAt(next,t);
                    double w=ease(end-.14,end,t);
                    for(int i=1;i<=6;i++){
                        double delta=dest[i]-v[i];
                        v[i]+=w*(i==4?IEEEremainder(delta,360):delta);
                    }
                    break;
                }
            }
            return new View(v[1],v[2],v[3],(float)v[4],(float)v[5],(float)v[6],(int)round(255*(1-ease(2.4,5.6,t))));
        }
        double cameraTime=t;
        if(t>=THRONE&&t<156.2){
            cameraTime=ceremony(t);
            if(takes.pace.duration(3)>=26&&t>=155.86)cameraTime=t;
        }else if(t>=156.2&&takes.recorded(true,t)){
            // Keep the throne in frame until the performer actually leaves the seat.
            var a=hero(t);
            double distance=hypot(a.x(),a.z()+41.43);
            cameraTime=156.2+.32*ease(0,.32,takes.pace.real(t)-takes.pace.real(156.2))+.88*ease(.1,3.0,distance);
        }
        double[] k=camera.at(cameraTime);
        // Follow performed blocking without following mouse jitter.
        if(t>=46.32&&t<128.5&&takes.recorded(true,t)){
            var a=hero(t);
            var ref=character("Sheepflub6",sheep,t);
            double move=ease(46.32,47,t)*(1-ease(58,60,t));
            double read=ease(58,60,t)*(1-ease(111.6,113.8,t));
            double close=ease(116.8,118.6,t)*(1-ease(123,125,t));
            double offX=(a.x-ref.x)*move,offY=(a.y-ref.y)*move;
            double offZ=(a.z-ref.z)*(move+read+close);
            k[1]=max(-39.9,k[1]+offX);k[2]+=offY;k[3]+=offZ;
            k[4]+=offX;k[5]+=offY;k[6]+=offZ;
            double follow=ease(123,125,t);
            k[4]+=(a.x-ref.x)*follow;k[6]+=(a.z-ref.z)*follow;
        }
        double dx=k[4]-k[1],dy=k[5]-k[2],dz=k[6]-k[3];
        return new View(X+k[1],k[2],Z+k[3],(float)toDegrees(atan2(-dx,dz)),
            (float)-toDegrees(atan2(dy,hypot(dx,dz))),(float)k[7],(int)round(255*(1-ease(2.4,5.6,t))));
    }
    // Pace cue 4 is the seat release, including a manual R in a free take.
    public static final double RISE=Pace.cues[4];
    public double afterRise(double t){return takes.pace.real(t)-takes.pace.real(RISE);}
    public View filmView(double t){
        if(t<RISE-1.25)return view(t);
        // Ease the final push to a medium close-up with headroom for the crown.
        double u=clamp((t-RISE+1.25)/1.25,0,1);
        View shot=view(RISE-1.25+1.25*(u-u*u*.5));
        int black=(int)round(255*ease(0,.68,afterRise(t)));
        return new View(shot.x,shot.y,shot.z,shot.yaw,shot.pitch-(float)(5*ease(0,1,u)),shot.fov,black);
    }
    public boolean hasHero(double t){return t>=37 && t<END;}
    public boolean hasAuthor(double t){return t>=109.2 && t<END;}
    public boolean hasBoat(double t){return t>=37 && t<THRONE && hero(t).seated();}
    public double[] hull(double t){ double[] recorded=takes.hull(t);return recorded==null?boat.linear((t-40)*20):recorded; }
    public Actor hero(double t){
        if(t<46.32){
            double[] b=hull(t);
            return takes.apply(true,t,new Actor("Sheepflub6",b[1]-X,b[2]-.12,b[3]-Z,b[4],(b[4]-6*ease(40,41,t)+12*(1-ease(39,40,t)))*(1-ease(45.75,46.32,t)),4+10*ease(42,43,t)-14*ease(45.75,46.32,t),false,true,0,0,false,0,0,false,false));
        }
        return takes.apply(true,t,character("Sheepflub6",sheep,t));
    }
    private Actor character(String name,Track track,double t){
        double[] a=track.at(t), b=track.at(t+.025), c=track.at(t-.025);
        boolean star=track==sheep;
        double speed=min(1,hypot(b[1]-c[1],b[3]-c[3])*4);
        if(star && t>=JUMP && t<JUMP+.7){
            double n=(t-JUMP)*20;
            a[2]=max(-63,-62+.455*n-.039*n*n);
        }
        if(star && t>=54 && t<54.5){
            double u=(t-54)*4; a[2]=-61-floor(u)-pow(u-floor(u),2);
        }
        double phase=star && t>=60&&t<124 ? (6.5-a[3])*4 : star&&t>=48&&t<60 ? -a[1]*4+4*(a[3]-.1) : track==glitch ? (-a[1]-a[3])*3.6 : t*12;
        return new Actor(name,a[1],a[2],a[3],a[4],a[5],a[6],!star&&t>=140,
            star&&t>=THRONE&&t<156.2,speed,phase,star&&((t>=126.35&&t<THRONE)||t>=157.15),
            star&&t>=126.9&&t<THRONE?(int)ceil((THRONE-t)*20):0,0,false,false);
    }
    public Actor author(double t){return takes.apply(false,t,character("GlitchTM",glitch,ceremony(t)));}
    public Actor guest(Guest g,double t){
        double yaw=toDegrees(atan2(g.x,-41.5-g.z));
        double actual=t;t=ceremony(t);
        return takes.guest(guests.indexOf(g),actual,new Actor(g.name,g.x,g.y,g.z,yaw+g.yaw,yaw+g.yaw*.21,g.pitch+52*ease(g.bow,g.bow+.29,t),t>=g.bow,false,0,0,false,0,0,false,false));
    }
    public List<Prop> cookies(double t){
        List<Prop> recorded=takes.props(t);
        if(recorded!=null)return recorded;
        if(t>=123.4 && t<126.35){
            double u=pow(clamp((t-126.20)/.15,0,1),2);
            return List.of(new Prop(-34.2-.32*u,-63+.94*u,-6.5,t-123.4));
        }
        if(t<157.3)return List.of();
        var out=new ArrayList<Prop>();
        for(int i=0;i<24;i++){
            double start=157.3+.24*i;
            if(start>t)break;
            double[] p=sheep.at(start);
            double angle=toRadians(p[5]), vx=-sin(angle)*.30,vz=cos(angle)*.30,vy=.1-.30*sin(toRadians(p[6]));
            double x=p[1],y=p[2]+1.32,z=p[3],ticks=(t-start)*20;
            for(int n=0;n<ticks;n++){
                double d=min(1,ticks-n);
                vy-=.04; x+=d*vx;y+=d*vy;z+=d*vz;
                if(y<=-63){y=-63;vy*=-.45;vx*=.59;vz*=.59;}
                vx*=.98;vy*=.98;vz*=.98;
            }
            out.add(new Prop(x,y,z,t-start));
        }
        return out;
    }
}
