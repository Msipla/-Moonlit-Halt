package dev.mispla.wayfarer;

/** Two equal links. Ground speed fixes the stance stroke. During the shorter
 * return, retract the unloaded pad, pass the other foot and set it down. */
record Stride(float kneeX,float kneeY,float kneeZ,float x,float y,float z) {
    static final float HIP=.76f, HEIGHT=.13f, LINK=1.21f;
    static final double PERIOD=1.18;
    static Stride pose(float fold,int side,int leg,double distance,float walking,float drop){
        double p=distance/PERIOD+(side==leg?.5:0);
        p-=Math.floor(p);
        double u=Math.max(0,(p-.60)/.40);
        double swing=.25*Math.pow(Math.sin(Math.PI*u),2);
        double sweep=PERIOD*(p-.30-Shift.cam((float)u,0,1));
        float stride=walking*(1-fold);
        float x=1.76f-.59f*fold;
        float y=(-1.46f-drop)*(1-fold)-.22f*fold+stride*(float)swing;
        float z=.68f*leg+stride*side*(float)sweep;
        float dx=x-HIP,dy=y-HEIGHT,dz=z-.68f*leg;
        double planar=dx*dx+dy*dy;
        float factor=(float)Math.sqrt(Math.max(0,(LINK*LINK-(planar+dz*dz)/4)/planar));
        return new Stride(HIP+dx/2-dy*factor,HEIGHT+dy/2+dx*factor,.68f*leg+dz/2,x,y,z);
    }
}
