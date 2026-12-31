package net.minecraft.world.phys;
public class AABB { final double a,b,c,d,e,f; public AABB(double a,double b,double c,double d,double e,double f){this.a=a;this.b=b;this.c=c;this.d=d;this.e=e;this.f=f;}
 public boolean contains(double x,double y,double z){ return x>=a&&x<=d&&y>=b&&y<=e&&z>=c&&z<=f; } }
