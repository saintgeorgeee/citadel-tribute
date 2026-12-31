package it.cov.core;

import java.util.*;
import java.nio.file.*;
import java.io.*;

/** Non-uniform monotone Hermite splines. A duplicated time is a hard cut. */
public final class Track {
    final double[][] keys, velocities;
    public Track(Path path, int width, int... angles) throws IOException {
        this(read(path,width,angles));
    }
    private static double[][] read(Path path,int width,int[] angles)throws IOException{
        var list=new ArrayList<double[]>(); int line=0;
        for(String row:Files.readAllLines(path)) {
            if (++line==1 || row.isBlank() || row.startsWith("#")) continue;
            double[] v=Arrays.stream(row.split(",")).mapToDouble(Double::parseDouble).toArray();
            if(v.length!=width+1 || Arrays.stream(v).anyMatch(x->!Double.isFinite(x)))
                throw new IOException(path+":"+line);
            if(!list.isEmpty()) {
                double[] p=list.getLast();
                if(v[0]<p[0]) throw new IOException("Out of order "+path+":"+line);
                if(v[0]>p[0]) for(int a:angles) v[a]=p[a]+Math.IEEEremainder(v[a]-p[a],360);
            }
            list.add(v);
        }
        if(list.size()<2) throw new IOException("Empty track "+path);
        return list.toArray(double[][]::new);
    }
    Track(double[][] rows){
        keys=rows;
        int width=keys[0].length-1;
        velocities=new double[keys.length][width+1];
        for(int i=1;i<keys.length-1;i++){
            double[] p=keys[i-1], k=keys[i], n=keys[i+1];
            double a=k[0]-p[0], b=n[0]-k[0];
            if(a*b==0) continue;
            for(int j=1;j<=width;j++){
                double u=(k[j]-p[j])/a, v=(n[j]-k[j])/b;
                if(u*v>0) velocities[i][j]=3*(a+b)/((a+2*b)/u+(2*a+b)/v);
            }
        }
    }
    public double[] at(double time) { return sample(time,false); }
    public double[] linear(double time) { return sample(time,true); }
    double[] motionAt(double time){return sample(time,true,true);}
    private double[] sample(double time,boolean linear){return sample(time,linear,false);}
    private double[] sample(double time,boolean linear,boolean motion){
        int l=0,r=keys.length;
        while(r-l>1){ int mid=(l+r)>>>1; if(keys[mid][0]<=time) l=mid; else r=mid; }
        double[] a=keys[l], value=a.clone();
        if(r==keys.length || time<=a[0])return value;
        double[] b=keys[r]; double dt=b[0]-a[0], u=(time-a[0])/dt;
        for(int j=1;j<a.length;j++){
            value[j]+=linear? u*(b[j]-a[j]) :
                u*u*(3-2*u)*(b[j]-a[j])+dt*u*(1-u)*((1-u)*velocities[l][j]-u*velocities[r][j]);
        }
        if(motion&&a.length==22){
            // Minecraft wraps the swing phase through 1 when the arm returns to rest.
            if(b[19]<a[19])value[19]=(a[19]+u*(1+b[19]-a[19]))%1;
            value[20]=a[19]==0?b[20]:a[20];
            value[21]=a[21];
        }
        return value;
    }
}
