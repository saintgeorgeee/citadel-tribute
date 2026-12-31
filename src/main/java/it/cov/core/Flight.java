package it.cov.core;

import static java.lang.Math.*;

/** Camera velocity is independent of spectator acceleration and frame rate. */
public final class Flight {
    private double x,y,z,yaw,pitch,vx,vy,vz,pan,tilt;
    private final float fov;
    public Flight(Show.View start){
        x=start.x();y=start.y();z=start.z();yaw=start.yaw();pitch=start.pitch();fov=start.fov();
    }
    public Show.View view(){return new Show.View(x,y,z,(float)yaw,(float)pitch,fov,0);}
    public void aim(double dt,Show.Actor a){
        double dx=Show.X+a.x()-x,dz=Show.Z+a.z()-z;
        double dy=a.y()+(a.crouch()?1.08:1.32)-y;
        if(hypot(dx,dz)<.1)return;
        double blend=-expm1(-dt/.115);
        double turn=IEEEremainder(toDegrees(atan2(-dx,dz))-yaw,360);
        yaw+=clamp(turn*blend,-130*dt,130*dt);
        pitch+=clamp((-toDegrees(atan2(dy,hypot(dx,dz)))-pitch)*blend,-100*dt,100*dt);
        pan=tilt=0;
    }
    public void step(double dt,double speed,double turn,double forward,double right,double up,
                     double horizontal,double vertical,double mouseX,double mouseY){
        double blend=-expm1(-dt/.16);
        double h=horizontal*turn,v=vertical*turn;
        yaw+=mouseX+h*dt+(pan-h)*.16*blend;
        pitch=clamp(pitch+mouseY+v*dt+(tilt-v)*.16*blend,-90,90);
        pan+=(h-pan)*blend;tilt+=(v-tilt)*blend;
        double scale=speed/max(1,sqrt(forward*forward+right*right+up*up));
        double a=toRadians(yaw);
        double dx=(-sin(a)*forward-cos(a)*right)*scale;
        double dz=(cos(a)*forward-sin(a)*right)*scale;
        double dy=up*scale;
        double rise=-expm1(-dt/.20);
        x+=dx*dt+(vx-dx)*.20*rise;
        y+=dy*dt+(vy-dy)*.20*rise;
        z+=dz*dt+(vz-dz)*.20*rise;
        vx+=(dx-vx)*rise;vy+=(dy-vy)*rise;vz+=(dz-vz)*rise;
    }
}
