// HaruomiOS / Orbit. Offline procedural texture. Coordinates measured in screen heights.
#include <iostream>
#include <cstdio>
#include <cmath>
#include <cstdlib>
#include <algorithm>
#include <cstdint>
using namespace std;
struct Col {
 double r,g,b;
 Col(double x=0):r(x),g(x),b(x){}
 Col(double x,double y,double z):r(x),g(y),b(z){}
 Col operator+(Col a)const{return {r+a.r,g+a.g,b+a.b};}
 Col operator*(double x)const{return {r*x,g*x,b*x};}
};
double sq(double x){return x*x;}
double sat(double x){return min(1.,max(0.,x));}
double smooth(double l,double h,double x){double s=sat((x-l)/(h-l));return s*s*(3-2*s);}
double bump(double x){return exp(-x*x);}
Col mix(Col a,Col b,double t){return a*(1-t)+b*t;}
double mix(double a,double b,double t){return a*(1-t)+b*t;}
double a,cx,cy,R;
Col metal(double x){return Col(x*.984,x,x*1.028);}
Col orb(double u,double v) {
 double z=sqrt(max(0.,1-u*u-v*v)), r=sqrt(u*u+v*v);
 double lite=.43*z-.24*u-.78*v;
 Col c=mix({64,1,4},{236,8,12},smooth(-.54,.5,lite));
 c=c+Col(24,35,19)*smooth(.16,.92,lite)+Col(42,4,1)*z;
 c=c+Col(125,35,20)*(pow(r,4)*sat(v*.8+u*.49+.25));
 c=c+Col(120,87,65)*(pow(r,9)*sat(-.83*u-.6*v));
 c=c+Col(44,37,23)*(pow(r,53)*sat(.5-.7*v));
 c=c+Col(57,45,44)*exp(-sq((v-.6*u+.41)/.24)-sq((u+.44)/.46));
 c=c+Col(48,25,22)*bump((v-.25*u-.73)/.1)*pow(z,1.2);
 return c;
}
double back(double x){return .475-.29*x-.055*cos(4.2*x+.6);}
double curve(double x){return cy+R*.62+.40*x-.37*x*x-.1*x*x*x;}
Col base(double x,double y) {
 double t=y-back(x);
 double d=sqrt(sq(x/R)+sq((y-cy)/R));
 if(d<=1) return orb(x/R,(y-cy)/R);
 double light=17+104*exp(-sq((x+.36)/.58)-sq((y-.3)/.31))+15*y;
 double h=1-smooth(-.42,.12,x);
 light+=24*bump((t+.2)/.24);
 light*=1-.48*smooth(.0,-.26,t);
 double f=x+.38;
 double rip=.5+.5*cos(230*(t+.035*sqrt(f*f+.2))+.7*cos(f*7));
 double gloss=10+105*bump((t+.11)/.15)+74*bump((t+.015)/.034);
 light=mix(light,gloss*(.84+(.055+.25*smooth(.11,.0,abs(t)))*rip)*(.71+.27*cos(5*f)),smooth(-.42,.03,t));
 light=light*(1-.38*smooth(-.004,.002,t))+47*bump((t+.001)/.0016);
 if(t>=0){
  double p=t+.046*sin(3.8*(x-.02))*smooth(0.,.35,t);
  double gl=smooth(-.5,.57,x);
  double g=(sin(405*p)+1)*.5;
  light=10+152*exp(-t*22)*(.75+.25*sin(6*x))+(40+130*gl)*bump((t-.153)/.091);
  light*=.59+.16*g+.27*pow(g,6);
  light+=36*pow(g,8)*bump((t-.025)/.103);
 }
 double shade=exp(-sq((x+.04)/R)-sq((y-cy-.025)/R));
 return metal(light*(1-.78*shade))+Col(46,1.9,1.3)*bump((d-1)/.46)*(.46-.35*(y-cy)/R);
}
Col scene(double x,double y) {
 double t=y-curve(x);
 if(t<0)return base(x,y)+Col(52)*bump(t/.001);
 double angle=y-.8*x;
 double s=(x+.045*cos(y*4)+.2*y+.04*sin(y*2.7+x*3.15))*(a<1?46:30);
 double u=2*(s-floor(s)) - 1;
 double z=sqrt(max(0.,1-u*u));
 double refr=.016*u/(.34+z);
 double bx=x+refr*1.3-.012*sin(y*6);
 double by=curve(x)+t*.42+.017*u-.025*z+.009*cos(x*29);
 Col c=base(bx,by);
 double l=8.+150*bump((x+.27+y*.11)/.27)+101*bump((x-.5)/.23)+64*bump((x-.14)/.08);
 l*=.5+.5*abs(cos(6*x-4*y));
 double bright=.38+.23*z+.16*u+.26*bump((u+.74)/.26);
 c=mix(c,metal(l*bright),.23+.76*smooth(.0,.24,t));
 double spec=24*bump((u+.86)/.10)+74*bump((u-.76)/.12)+8*u+5*sin(u*4)+11;
 c=c*(.46+.35*z-.16*u)+metal(spec)*(.25+.75*sat(.55+cos(angle*7)));
 c=c+metal(156*bump(t/.0012)+87*bump((t-.006)/.002)+33*bump(t/.02));
 double occ=1-.71*smooth(.6,1.,y);
 return c*occ;
}
int main(int n,char**v){
 int w=atoi(v[1]),h=atoi(v[2]); a=w/double(h);
 cx=a*(a<1?.58:.59); cy=(a<1?.405:.439); R=min(.177*a,.179);
 printf("P6\n%d %d\n255\n",w,h);
 uint32_t seed=2159114;
 for(int j=0;j<h;j++)for(int i=0;i<w;i++){
  Col c;
  for(int p=0;p<4;p++)c=c+scene((i+(p%2+.5)*.5)/h-cx,(j+(p/2+.5)*.5)/h)*.25;
  seed^=seed<<13;seed^=seed>>17;seed^=seed<<5;
  double noise=((seed&255)+((seed>>8)&255)+((seed>>16)&255)-382.5)*.020;
  for(double k:{c.r,c.g,c.b})putchar(int(min(255.,max(k+noise,0.))));
 }
}
