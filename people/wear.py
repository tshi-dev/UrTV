"""the shemagh with its agal, and the hijab: laid, pressed and arranged by hands (sim.py does the physics). x = the person's left, y up, z forward"""
from bl import *; import sim; from sim import path,blend,hold
def curve(f,r,c,gap,k,seg=160,flat=9):
    """middle line of a cord that lies on the head: k = 0 lower, 1 upper; gap = room for the cloth"""
    a=np.linspace(0,2*math.pi,seg,endpoint=False); d=np.stack([np.sin(a),0*a,np.cos(a)],1); up=(2*k-1)*c*.93; lo,hi=np.full(seg,.2),np.full(seg,1.9); pt=lambda R:np.stack([d[:,0]*R,r.y0+up+r.t*d[:,2]*R,r.cz+d[:,2]*R],1)
    for _ in range(24): R=(lo+hi)/2; o=f(pt(R))>gap+c; hi=np.where(o,R,hi); lo=np.where(o,lo,R)
    F=np.fft.rfft(R); F[flat:]=0; return pt(np.fft.irfft(F,seg))
def tube(P,c,J=14,twist=0,amp=0.,strands=3):
    seg=len(P); t=np.roll(P,-1,0)-np.roll(P,1,0); t/=np.linalg.norm(t,axis=1)[:,None]; n=np.cross(t,[0,1,0]); n/=np.linalg.norm(n,axis=1)[:,None]; b=np.cross(n,t); q=np.linspace(0,2*math.pi,J,endpoint=False); s=np.arange(seg)/seg*2*math.pi
    V=np.concatenate([P+(c*(1+amp*(np.abs(np.cos((strands*x+twist*s)/2))-.6)))[:,None]*(n*math.cos(x)+b*math.sin(x)) for x in q]); return V,np.array([(i*seg+j,i*seg+(j+1)%seg,((i+1)%J)*seg+(j+1)%seg,((i+1)%J)*seg+j) for i in range(J) for j in range(seg)])
def surf(f,x,y): z=np.linspace(3.2,-1,300); d=f(np.stack([z*0+x,z*0+y,z],1)); return float(z[np.argmax(d<.05)])
def over(f,x,z): y=np.linspace(8.2,3.6,300); d=f(np.stack([y*0+x,y,y*0+z],1)); return float(y[np.argmax(d<.05)])
def zig(A,Bp,n,u,w,depth):
    """lays a row into n folds between two places; w = the way the folds stand out"""
    return np.array(A)*(1-u)[:,None]+np.array(Bp)*u[:,None]+np.array(w)*(depth*(.5-.5*np.cos(2*math.pi*n*u)))[:,None]
def shemagh(f,r,side=13.4,h=.13,front=1.62,style=("front","front"),c=.078,gap=.075,snap=None,kind="cotton",rowr=4.9,folds=4,fq=1.):
    UV,F,a,b=sim.triangle(side,h); X=np.stack([a,0*a+r.top+.13,r.cz+front-b],1); q=sim.Cloth(X,F,X.copy(),kind); q.collider(*f.mesh); rr=np.hypot(a,front-b); ph=np.arctan2(a,front-b)
    crown=np.nonzero(rr<.24)[0]; edge={s:np.nonzero((np.abs(a-s*2.75)<.32)&(b<.42))[0] for s in(1,-1)}; say=snap or (lambda *_:0)
    H_=[(crown,path(X[crown],[(0,r.top+.05,r.cz)]))]+[(edge[s],path(X[edge[s]],[(s*2.3,9.5,2.0),(s*1.62,8.3,1.75),(s*1.36,7.75,1.40)])) for s in(1,-1)]
    q.stage("lay",int(46*fq),H_); say("1lay",q.X,F)
    # the agal closes round the head and stays
    rings=[curve(f,r,c,gap,k) for k in(0,1)]
    for k,P in enumerate(rings):
        V,G=tube(P,c); m=np.array([0,0,r.cz]); W=V.copy(); W[:,[0,2]]=(V[:,[0,2]]-m[[0,2]])*1.75+m[[0,2]]; q.collider(V,G,thick=.02,fric=25,keys=W)
    HE=[(crown,hold(q.X[crown]))]+[(edge[s],hold(q.X[edge[s]])) for s in(1,-1)]
    q.stage("agal",int(34*fq),HE,moves=.7); say("2agal",q.X,F)
    lvl=np.minimum(*[np.abs(q.X[:,1]-(r.y0+r.t*(q.X[:,2]-r.cz))) for _ in(0,1)]); band=np.nonzero((lvl<.10)&(rr<2.3))[0]; print("under the agal",len(band)); Hb=[(np.union1d(band,crown[:0]),hold(q.X[np.union1d(band,crown[:0])]))]
    HH=list(Hb); keep=[]
    for s,k in zip((1,-1),style):
        if k=="front":
            e=math.acos(front/rowr); lo,hi=e+.015,e+.95; I=np.nonzero((np.abs(rr-rowr)<h*.75)&(s*ph>lo)&(s*ph<hi))[0]; u=(s*ph[I]-lo)/(hi-lo); y0=6.15; z0,z1=surf(f,.95,y0),surf(f,1.7,y0); dep=(hi-lo)*rowr/(2*folds)*.92; E=zig((s*.92,y0,z0+.10),(s*1.78,y0+.05,z1+.05),folds,u,(s*.12,0,1),dep); E[:,1]+=-(rr[I]-rowr); M=(q.X[I]+E)/2+np.array([s*.35,.25,.9]); HH.append((I,blend(q.X[I],M,E))); keep.append((I,E))
        else:
            I=np.nonzero((np.abs(s*a-5.0)<.75)&(b<1.6))[0]; P0=q.X[I]; HH.append((I,path(P0,[(s*2.3,7.3,2.0),(s*2.35,8.0,.6),(s*1.9,over(f,1.5,-.4)+.55,-.8),(s*1.25,6.9,-1.5)])))
    q.stage("ends",int(56*fq),HH); say("3ends",q.X,F)
    q.stage("rest",int(40*fq),Hb,damp=2.); say("4rest",q.X,F); return q.X,UV,F,rings,(a,b)
def hijab(f,r,chin,L=18.5,Wd=7.2,short=7.0,h=.13,front=1.40,snap=None,fq=1.,take=5.7,folds=5,gather=4.6):
    UV,F=sim.grid(int(L/h),int(Wd/h),h); a=UV[:,0]-short; b=UV[:,1]; X=np.stack([a,0*a+r.top+.13,r.cz+front-b],1); q=sim.Cloth(X,F,X.copy(),"crepe"); q.collider(*f.mesh,thick=.03); say=snap or (lambda *_:0)
    crown=np.nonzero(np.hypot(a,front-b)<.45)[0]; j=2.85; ch={s:np.nonzero((np.abs(a-s*j)<.22)&(b<.34))[0] for s in(1,-1)}; cy,cz_=chin[1]-.13,chin[2]-.16
    tm={s:np.nonzero((np.abs(a-s*1.25)<.16)&(b<.16))[0] for s in(1,-1)}
    H_=[(crown,path(X[crown],[(0,r.top+.05,r.cz)]))]+[(ch[s],path(X[ch[s]],[(s*2.6,9.0,2.3),(s*1.7,7.5,2.5),(s*(.16 if s>0 else .10),cy-(.0 if s>0 else .06),cz_+(.10 if s>0 else .0))])) for s in(1,-1)]
    q.stage("lay",int(56*fq),H_); say("1lay",q.X,F)
    I=np.nonzero((np.abs(a-take)<h*.75)&(b<gather))[0]; u=b[I]/gather; A0=(-.95,over(f,-.95,.75)+.12,.95); A1=(-1.55,over(f,-1.5,.0)+.10,.05); E=zig(A0,A1,folds,u,(-.15,1.,.25),gather/(2*folds)*.55); M=(q.X[I]*.4+E*.6)+np.array([.3,.5,1.7]); hc=[(ch[s],hold(q.X[ch[s]])) for s in(1,-1)]+[(crown,hold(q.X[crown]))]
    q.stage("wrap",int(64*fq),hc+[(I,blend(q.X[I],M,E))]); say("2wrap",q.X,F)
    I2=I[(u<.12)|((u>.45)&(u<.55))]; q.stage("rest",int(48*fq),hc[:2]+[(I2,hold(q.X[I2]))],damp=2.); say("3rest",q.X,F); return q.X,UV,F,(a,b)
