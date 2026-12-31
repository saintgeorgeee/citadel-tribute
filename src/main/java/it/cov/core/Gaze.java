package it.cov.core;

import static java.lang.Math.*;

/** Symmetric filtering at capture times, then continuous monotone interpolation.
 * The source track already unwraps angles. Never mix samples across cuts. */
final class Gaze {
    static Track filter(Track raw, int strength,boolean sheep){
        if(strength==0)return null;
        double[][] rows=raw.keys, out=new double[rows.length][4];
        int start=0;
        for(int end=1;end<=rows.length;end++){
            if(end<rows.length&&!cut(rows[end-1],rows[end]))continue;
            for(int i=start;i<end;i++){
                double[] a=rows[i];
                out[i][0]=a[0];
                double sigma=strength==1?.058:.105;
                if(sheep) sigma*=1-.48*Show.ease(150,153,a[0]);
                double sum=0;
                for(int j=max(start,i-8);j<min(end,i+9);j++){
                    double dt=(rows[j][0]-a[0])/sigma, weight=exp(-.5*dt*dt);
                    for(int k=1;k<=3;k++)out[i][k]+=weight*rows[j][k+3];
                    sum+=weight;
                }
                for(int k=1;k<=3;k++)out[i][k]/=sum;
            }
            start=end;
        }
        // Insert a duplicate key at the cut so a spline never sweeps through a teleport.
        var keys=new java.util.ArrayList<double[]>();
        for(int i=0;i<rows.length;i++){
            if(i>0&&cut(rows[i-1],rows[i])){
                double[] hold=out[i-1].clone();hold[0]=out[i][0];keys.add(hold);
            }
            keys.add(out[i]);
        }
        return new Track(keys.toArray(double[][]::new));
    }
    private static boolean cut(double[] a,double[] b){
        return a[0]>=b[0]||b[0]-a[0]>.15||abs(b[1]-a[1])>2||abs(b[3]-a[3])>2
            ||(a.length>10&&a[10]!=b[10])||(a[0]<Show.THRONE&&b[0]>=Show.THRONE);
    }
}
