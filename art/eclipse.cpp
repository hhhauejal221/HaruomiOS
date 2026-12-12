// Eclipse. Procedural ribbed sphere under a red rim light for the lock face.
// g++ -O3 -std=c++17 art/eclipse.cpp -o build/eclipse
// build/eclipse | convert ppm:- -quality 95 native/assets/eclipse.webp
#include <algorithm>
#include <cmath>
#include <cstdio>
using namespace std;
struct RGB{
    double r,g,b;
    RGB operator+(RGB o)const{return {r+o.r,g+o.g,b+o.b};}
    RGB operator*(double x)const{return {r*x,g*x,b*x};}
};
double sq(double x){return x*x;}
double cap(double x){return min(1.,max(0.,x));}
double mix(double a,double b,double x){return a+(b-a)*x;}
double smooth(double a,double b,double t){double s=cap((t-a)/(b-a));return s*s*(3-2*s);}
RGB sample(double x,double y){
    double d=hypot(x,y),t=atan2(y,x);
    double key=0.76*cos(t)-0.65*sin(t);
    double fade=1-smooth(.84,1.0,d);
    RGB black={9,9,11};
    if(d>.755){
        double delta=d-.755;
        double glow=(.05+.94*pow(cap(key*.61+.39),1.65))*(.49*exp(-delta*23)+.56*exp(-delta*8));
        return black+(RGB{171,8,2}*glow+RGB{17,17,18}*cap(-key)*exp(-delta*24))*fade;
    }
    double a=x/.755,b=y/.755,c=sqrt(max(0.,1-a*a-b*b));
    // Cut grooves around an axis tilted into the camera.
    double ang=asin(clamp(.474*a+.814*b+.336*c,-1.,1.));
    double k=ang*109+0.4*cos(ang*5);
    double groove=.5+.5*sin(k);
    double half=pow(groove,.5);
    double light=smooth(-.31,.31,.75*a-.63*b-1.12*c+.08*sin(k));
    double lobe=pow(cap(.87*a-.44*b+.15*c),3);
    double reflection=cap(.48+.52*cos(k-.8));
    double grain=(sin(x*9123+y*5135)*sin(8066*x-13201*y)+cos(13499*x-10*y))*.60;
    RGB surface=RGB{11,11,13}+RGB{15,15,16}*(.35+.65*cap(-a*.65-b*.8))*(.22+.65*groove)
                +RGB{1,1,1}*grain;
    surface=surface+RGB{10,10,13}*(reflection*pow(cap(-.82*a-.25*b+.46*c),7));
    surface=surface+RGB{119,2,0}*((.45+.55*reflection)*pow(cap(.71*a-.69*b+.43*c),5));
    surface=surface+RGB{202,22,12}*(light*(.59+.56*half));
    surface=surface+RGB{98,69,52}*(lobe*light*pow(reflection,3));
    surface=surface+RGB{28,33,38}*(pow(cap(1-c),3)*cap(-key));
    double line=exp(-180*(.755-d));
    surface=surface+RGB{86,66,44}*(line*cap(key+.4));
    return surface;
}
int main(){
    constexpr int n=1280;
    printf("P6\n%d %d\n255\n",n,n);
    for(int j=0;j<n;j++)for(int i=0;i<n;i++){
        RGB c=sample(2*(i+.5)/n-1,2*(j+.5)/n-1);
        for(double v:{c.r,c.g,c.b})putchar(int(255*cap(v/255)+.5));
    }
}
