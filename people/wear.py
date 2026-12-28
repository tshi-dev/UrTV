"""the shemagh with its agal, and the hijab: laid, pressed and arranged by hands (sim.py does the physics). x = the person's left, y up, z forward"""
from bl import *; import sim; from sim import path,blend,hold
def curve(f,r,c,gap,k,seg=480,flat=9):
    """middle line of a cord that lies on the head: k = 0 lower, 1 upper; gap = room for the cloth"""
    a=np.linspace(0,2*math.pi,seg,endpoint=False); d=np.stack([np.sin(a),0*a,np.cos(a)],1); up=(2*k-1)*c*.93; lo,hi=np.full(seg,.2),np.full(seg,1.9); pt=lambda R:np.stack([d[:,0]*R,r.y0+up+r.t*d[:,2]*R,r.cz+d[:,2]*R],1)
    for _ in range(24): R=(lo+hi)/2; o=f(pt(R))>gap+c; hi=np.where(o,R,hi); lo=np.where(o,lo,R)
    F=np.fft.rfft(R); F[flat:]=0; return pt(np.fft.irfft(F,seg))
def tube(P,c,J=16,twist=0,amp=0.,strands=3):
    seg=len(P); t=np.roll(P,-1,0)-np.roll(P,1,0); t/=np.linalg.norm(t,axis=1)[:,None]; n=np.cross(t,[0,1,0]); n/=np.linalg.norm(n,axis=1)[:,None]; b=np.cross(n,t); q=np.linspace(0,2*math.pi,J,endpoint=False); s=np.arange(seg)/seg*2*math.pi
    V=np.concatenate([P+(c*(1+amp*(np.abs(np.cos((strands*x+twist*s)/2))-.6)))[:,None]*(n*math.cos(x)+b*math.sin(x)) for x in q]); return V,np.array([(i*seg+j,i*seg+(j+1)%seg,((i+1)%J)*seg+(j+1)%seg,((i+1)%J)*seg+j) for i in range(J) for j in range(seg)])
def surf(f,x,y): z=np.linspace(3.2,-1,300); d=f(np.stack([z*0+x,z*0+y,z],1)); return float(z[np.argmax(d<.05)]) if (d<.05).any() else .75
def over(f,x,z): y=np.linspace(8.2,3.6,300); d=f(np.stack([y*0+x,y,y*0+z],1)); return float(y[np.argmax(d<.05)])
def zig(A,Bp,n,u,w,depth):
    """lays a row into n folds between two places; w = the way the folds stand out"""
    return np.array(A)*(1-u)[:,None]+np.array(Bp)*u[:,None]+np.array(w)*(depth*(.5-.5*np.cos(2*math.pi*n*u)))[:,None]
def pleat(u,W,n,width):
    """a row of n true folds: walking the length u along the zigzag gives (sideways, outwards); nothing is stretched"""
    half=W/(2*n); dx=width/(2*n); dz=math.sqrt(max(half**2-dx**2,0)); k=np.clip(np.floor(u/half),0,2*n-1); t=u/half-k; up=(k%2==0); return (k+t)*dx,np.where(up,t,1-t)*dz
def lane(f,xs,ys,off):
    """how far in front the body reaches along a hanging strip, made smooth: the cloth never has to bend sharply"""
    z=np.array([max(surf(f,x,y) for x in xs) for y in ys])+off; k=np.ones(9)/9
    for _ in range(3): z=np.maximum(z,np.convolve(np.pad(z,4,"edge"),k,"valid"))
    return np.convolve(np.pad(z,4,"edge"),k,"valid")
def calm(X,a,b,f,h,A=1.9,Bm=1.0,sg=.22,peak=.10,even=True):
    """the folded front edge is ironed: smooth over the forehead, the same on both sides, one soft peak"""
    Y=X.copy(); q=h*2**-.5; rows=np.round(b/q).astype(int)
    for c in range(int(Bm*1.3/q)):
        r=np.nonzero(rows==c)[0]; r=r[np.argsort(a[r])]; Z=X[r]; M=(Z+Z[::-1]*[-1,1,1])/2 if even else Z; d=(a[r][:,None]-a[r][None]); K=np.exp(-.5*(d/sg)**2); K/=K.sum(1)[:,None]; G=K@M; G=G+K@(M-G); t=lambda x:np.clip(x,0,1)**2*(3-2*np.clip(x,0,1)); w=(1-t((np.abs(a[r])-A*.55)/(A*.45)))*(1-t((b[r]-Bm*.4)/(Bm*.6))); G=G+np.array([0,1.,.35])*(peak*np.exp(-(np.abs(a[r])/.20)**1.6)*np.exp(-(b[r]/.30)**2))[:,None]; Y[r]=Z+(G-Z)*w[:,None]
    for _ in range(4): d,g=f(Y,True); Y=Y+g*np.maximum(.045-d,0)[:,None]
    return Y
def shemagh(f,r,side=9.5,h=.09,front=1.62,style=("front","front"),c=.060,gap=.065,snap=None,kind="cotton",folds=3,band_w=1.9,wide=.80,x0=1.02,v0=3.2,y0=7.40,ga=4.2,fq=1.,bend=None,hold_rest=False):
    UV,F,a,b=sim.triangle(side,h); X=np.stack([a,0*a+r.top+.13,r.cz+front-b],1); q=sim.Cloth(X,F,X.copy(),kind); q.collider(*f.mesh); rr=np.hypot(a,front-b); say=snap or (lambda *_:0)
    crown=np.nonzero(rr<.24)[0]; edge={s:np.nonzero((np.abs(a-s*2.7)<.30)&(b<.35))[0] for s in(1,-1)}
    H_=[(crown,path(X[crown],[(0,r.top+.05,r.cz)]))]+[(edge[s],path(X[edge[s]],[(s*2.3,9.5,2.0),(s*1.6,8.3,1.8),(s*1.22,7.85,1.45)])) for s in(1,-1)]
    q.stage("lay",int(46*fq),H_,bend=bend); say("1lay",q.X,F)
    rings=[curve(f,r,c,gap,k) for k in(0,1)]
    for k,P in enumerate(rings):
        V,G=tube(P,c); W=V.copy(); W[:,0]*=1.75; W[:,2]=(V[:,2]-r.cz)*1.75+r.cz; q.collider(V,G,thick=.02,fric=25,keys=W)
    q.stage("agal",int(34*fq),[(crown,hold(q.X[crown]))]+[(edge[s],hold(q.X[edge[s]])) for s in(1,-1)],moves=.7,bend=bend); say("2agal",q.X,F)
    lvl=np.abs(q.X[:,1]-(r.y0+r.t*(q.X[:,2]-r.cz))); band=np.nonzero((lvl<.10)&(rr<2.3))[0]; Hb=[(band,hold(q.X[band]))]; print("under the agal",len(band)); HH=list(Hb)+[(edge[s],hold(q.X[edge[s]])) for s,k in zip((1,-1),style) if k=='front']
    V_=np.nonzero((np.abs(a)<.75)&(b<.30))[0]; HH.append((V_,hold(q.X[V_])))
    for s,k in zip((1,-1),style):
        if k=="front": # folds run along the edge, from the cheek down over the chest
            I=np.nonzero((s*a>v0+.25)&(s*a<7.4)&(b<band_w))[0]; x,z=pleat(b[I],band_w,folds,wide); ys=np.linspace(y0,3.3,60); ln=lane(f,(x0,x0+wide*.5,x0+wide),ys,.10); y=y0-(s*a[I]-v0); E=np.stack([s*(x0+x),y,np.interp(-y,-ys,ln)+z],1); M=(q.X[I]+E)/2+np.array([s*.5,.35,1.0]); HH.append((I,blend(q.X[I],M,E)))
        else: # taken over the shoulder to the back
            I=np.nonzero((np.abs(s*a-ga)<.6)&(b<1.3))[0]; HH.append((I,path(q.X[I],[(s*2.0,7.35,1.75),(s*2.15,7.65,.6),(s*1.75,over(f,1.5,-.3)+.35,-.35),(s*1.45,over(f,1.45,-.7)+.12,-.75)])))
    q.stage("ends",int(60*fq),HH,bend=bend); say("3ends",q.X,F); q.stage("rest",int(44*fq),Hb,damp=2.,bend=bend); say("4rest",q.X,F); X=calm(q.X,a,b,f,h,even=style[0]==style[1]); return X,UV,F,rings,(a,b)
def oval(f,eye,chin,rx=.86,up=.80):
    """the way of the scarf's edge round the face, from the hairline to under the chin; and how long it is"""
    th=np.linspace(0,math.pi,90); top,bot=eye[1]+up,chin[1]-.12; x=rx*np.sin(th)**.90; y=(top+bot)/2+(top-bot)/2*np.cos(th); z=np.array([surf(f,a_,b_) for a_,b_ in zip(x,y)])+.09; z=np.minimum(z,1.62); z[-14:]=np.minimum(z[-14:],np.linspace(z[-15],chin[2]-.22,14)); k=np.ones(9)/9
    for _ in range(2): z=np.convolve(np.pad(z,4,"edge"),k,"valid")
    C=np.stack([x,y,z],1); return C,np.r_[0,np.cumsum(np.linalg.norm(np.diff(C,axis=0),axis=1))]
def hijab(f,r,chin,eye,L=18.5,Wd=7.2,short=7.0,h=.11,front=1.40,snap=None,fq=1.,take=6.6,folds=5,gather=3.4,bend=None,rows=.15,sx=1.02,sz=.40):
    UV,F=sim.grid(int(L/h),int(Wd/h),h); a=UV[:,0]-short; b=UV[:,1]; X=np.stack([a,0*a+r.top+.13,r.cz+front-b],1); q=sim.Cloth(X,F,X.copy(),"crepe"); q.collider(*f.mesh,thick=.03); say=snap or (lambda *_:0)
    crown=np.nonzero(np.hypot(a,front-b)<.40)[0]; C,ln=oval(f,eye,chin); I0=np.nonzero((np.abs(a)<ln[-1])&(b<rows))[0]; t=np.abs(a[I0]); E=np.stack([np.interp(t,ln,C[:,i]) for i in range(3)],1); s=np.where(a[I0]<0,-1.,1.); low=np.clip((t-ln[-1]+.7)/.7,0,1); oc=(C[:,1].max()+C[:,1].min())/2; ou=np.stack([E[:,0],(E[:,1]-oc)*.7,0*t],1); ou/=np.linalg.norm(ou,axis=1)[:,None]+1e-9; ou=ou*.62+np.array([0,0,-.78]); ou=ou*(1-low[:,None])+low[:,None]*np.array([0,-.75,-.3]); E+=ou*b[I0][:,None]; E[:,0]=s*np.maximum(E[:,0],.05); E+=low[:,None]*np.where(s[:,None]>0,1,0)*np.array([0,-.02,.11]); M=(X[I0]+E)/2+np.stack([s*(.35+.9*np.sin(np.clip(t/ln[-1],0,1)*math.pi)),.2+0*t,.9*np.clip(t/ln[-1],0,1)],1)
    q.stage("lay",int(64*fq),[(crown,path(X[crown],[(0,r.top+.05,r.cz)])),(I0,blend(X[I0],M,E))],bend=bend); say("1lay",q.X,F)
    I=np.nonzero((np.abs(a-take)<.34)&(b<gather))[0]; v=a[I]-take; x,z=pleat(b[I],gather,folds,.62); yy=max(over(f,-1.0,.35),over(f,-1.6,.35))
    E2=np.stack([-sx-x,yy+.10+z*.9,sz-v],1); M2=(q.X[I]*.45+E2*.55)+np.array([.2,.15,1.7]); hc=[(I0,hold(q.X[I0])),(crown,hold(q.X[crown]))]
    q.stage("wrap",int(70*fq),hc+[(I,blend(q.X[I],M2,E2))],bend=bend); say("2wrap",q.X,F)
    q.stage("rest",int(50*fq),[hc[0],(I[np.abs(v)<.06],hold(q.X[I[np.abs(v)<.06]]))],damp=2.,bend=bend); say("3rest",q.X,F); return q.X,UV,F,(a,b)
