"""one head for everybody: neutral, looking straight ahead, left and right the same. Units: 1 = 10 cm. x = the person's left, y = up, z = forward.
The quad cage and its shapes are the CC0 MakeHuman base; proportions are fitted to averages.json, then softly stylised here."""
import numpy as np,json,os,math
D=os.path.dirname(os.path.abspath(__file__)); z=np.load(D+"/base.npz"); V0=z["V"].astype(float); F=z["F"].astype(int); G=z["G"].astype(str); TN={str(n):i for i,n in enumerate(z["tn"])}; TO=z["to"]; TI=z["ti"].astype(int); TD=z["td"].astype(float)
def vs(*g): u=np.unique(F[np.isin(G,g)]); return u[u>=0]
BODY=vs("body"); EYE=vs("helper-l-eye"); EYER=vs("helper-r-eye"); TEETH=vs("helper-upper-teeth","helper-lower-teeth"); TONGUE=vs("helper-tongue")
OC,IC,AL,MC,SN,NA,TIP,GN,ST=2886,2925,3169,3253,343,136,2109,2280,520
def _mirror():
    M=np.arange(len(V0)); 
    def near(A,B):
        for i in range(0,len(A),500): d=((V0[A[i:i+500]]*[-1,1,1])[:,None]-V0[B][None]); M[A[i:i+500]]=B[np.argmin((d**2).sum(2),1)]
    near(BODY,BODY); near(EYE,EYER); near(EYER,EYE); near(TEETH,TEETH); near(TONGUE,TONGUE); return M
MIR=_mirror(); sym=lambda V:(V+V[MIR]*[-1,1,1])/2
def add(V,n,w):
    """n may start its last part with ~ : both sides"""
    if abs(w)<1e-6: return
    if w<0 and n.endswith("-incr"): n=n[:-5]+"-decr"; w=-w
    elif w<0:
        for a,b in(("-up","-down"),("-out","-in"),("-forward","-backward"),("-convex","-concave")):
            if n.endswith(a): n=n[:-len(a)]+b; w=-w; break
    for m in ([n.replace("~","l-"),n.replace("~","r-")] if "~" in n else [n.replace("@","left"),n.replace("@","right")] if "@" in n else [n]):
        j=TN[m]; s=slice(TO[j],TO[j+1]); V[TI[s]]+=w*TD[s]
RACE=dict(caucasian=.74,african=.16,asian=.10)
def macro(V,age,male,weight):
    """age: 0 child, 1 young, 2 old"""
    A={"child":max(0,1-age),"young":1-abs(1-age),"old":max(0,age-1)}
    for a,wa in A.items():
        for g,wg in (("male",male),("female",1-male)):
            for r,wr in RACE.items(): add(V,f"macro/{r}-{g}-{a}",wa*wg*wr)
            if weight: add(V,f"macro/universal-{g}-{a}-averagemuscle-{'max' if weight>0 else 'min'}weight",wa*wg*abs(weight))
EY0,EZ0=8.216,1.305
FIT=[("nose/nose-scale-horiz-incr",AL,0),("mouth/mouth-scale-horiz-incr",MC,0),("eyes/~eye-trans-out",IC,0),("eyes/~eye-scale-incr",OC,0)]
def measure(V): return dict(eye_outer_width=200*V[OC,0],eye_inner_width=200*V[IC,0],nose_width=200*V[AL,0],mouth_width=200*V[MC,0],nasion_to_subnasale=100*(V[NA,1]-V[SN,1]),subnasale_to_chin=100*(V[SN,1]-V[GN,1]))
def smooth(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def shape(p):
    V=V0.copy(); macro(V,p.get("age",1.),p.get("male",1.),p.get("weight",0)); 
    for n,w in p.get("face",{}).items(): add(V,n,w)
    V=sym(V); goal=p.get("goal")
    if goal: # pull the measured widths to the goal, a few rounds: each shape moves its own point
        for _ in range(6):
            for n,key in (("eyes/~eye-trans-out","eye_inner_width"),("eyes/~eye-scale-incr","eye_outer_width"),("nose/nose-scale-horiz-incr","nose_width"),("mouth/mouth-scale-horiz-incr","mouth_width"),("nose/nose-scale-vert-incr","nasion_to_subnasale"),("chin/chin-height-incr","subnasale_to_chin")):
                if key not in goal: continue
                m=measure(V)[key]; U=V.copy(); add(U,n,.1); g=(measure(sym(U))[key]-m)/.1
                if abs(g)>1e-3: add(V,n,float(np.clip((goal[key]-m)/g,-.5,.5))); V=sym(V)
    e=(V[EYE].min(0)+V[EYE].max(0))/2; k=p.get("grow",1.); V=(V-e*[0,1,1])*k+e*[0,1,1]; V[:,1]+=EY0-e[1]; V[:,2]+=EZ0-e[2]; return V # everybody's eyes at one height
EXPR=dict(calm={"expr/mouth-corner-puller":.18,"expr/eyebrows-@-inner-up":.22},
 smile={"expr/mouth-corner-puller":.9,"expr/mouth-parling":.62,"expr/mouth-open":.05,"expr/eye-@-slit":.08,"expr/eyebrows-@-up":.10,"expr/eyebrows-@-inner-up":.25},
 laugh={"expr/mouth-corner-puller":.95,"expr/mouth-open":.31,"expr/mouth-parling":.42,"expr/eye-@-slit":.3,"expr/eyebrows-@-up":.2,"expr/eyebrows-@-inner-up":.35},
 win={"expr/mouth-corner-puller":.75,"expr/mouth-open":.25,"expr/mouth-parling":.3,"expr/eyebrows-@-up":.45,"expr/eyebrows-@-inner-up":.55,"expr/eye-@-opened-up":.5},
 lose={"expr/mouth-depression":.55,"expr/eyebrows-@-inner-up":1.25,"expr/eye-@-closure":.22,"expr/mouth-compression":.2})
C0=(V0[EYE].min(0)+V0[EYE].max(0))/2; _d=np.linalg.norm(V0[BODY]-C0,axis=1); LID=BODY[(_d>.149)&(_d<.163)&(V0[BODY][:,2]>C0[2]+.05)]; LIDS=np.concatenate([LID,MIR[LID]])
def ballfit(V):
    """the round eye that the lids lie on: centre and radius by least squares"""
    P=V[LID]; A=np.concatenate([2*P,np.ones((len(P),1))],1); x=np.linalg.lstsq(A,(P**2).sum(1),rcond=None)[0]; return x[:3],math.sqrt(x[3]+x[:3]@x[:3])
_E=np.array(sorted({(min(a,b),max(a,b)) for f in F[G=="body"] for a,b in zip(f,np.roll(f,-1)) if a>=0 and b>=0}))
def soften(V,ce,n,lam=.5):
    """simple forms: a light smoothing of cheeks, brow and jaw; lids, lips, nose tip and ears stay"""
    m=np.zeros(len(V)); m[BODY]=1; P=V
    for sx in(1,-1): m*=smooth(.20,.34,np.linalg.norm(P-ce*[sx,1,1],axis=1))
    st=V[ST]; m*=smooth(.8,1.5,np.sqrt((P[:,0]/.32)**2+((P[:,1]-st[1])/.16)**2)+10*(P[:,2]<st[2]-.55)); m*=smooth(.8,1.5,np.sqrt((P[:,0]/.20)**2+((P[:,1]-V[TIP,1])/.20)**2)+10*(P[:,2]<st[2]-.4)); m*=1-smooth(.68,.74,np.abs(P[:,0]))*(P[:,1]>V[SN,1]-.35)*(P[:,1]<ce[1]+.35)*(P[:,2]<1.0)
    i,j=_E.T; deg=np.bincount(i,minlength=len(V))+np.bincount(j,minlength=len(V)); deg=np.maximum(deg,1)[:,None]
    for _ in range(n):
        for k in(lam,-lam*.95): 
            S=np.zeros_like(V); np.add.at(S,i,V[j]); np.add.at(S,j,V[i]); V=V+(k*m)[:,None]*(S/deg-V)
    return V
def warp(P,p,ce,r0):
    """softly stylised: round open eyes, a larger head on a slimmer neck and shoulders"""
    s=p.get("eye",1.08); ku,kd=p.get("lids",(1.62,1.18)); W=P.copy()
    for sx in (1,-1):
        q=(P-ce*[sx,1,1]); rho=np.linalg.norm(q,axis=1)+1e-9; w=1-smooth(1.15*r0,2.3*r0,rho); w*=q[:,2]>-.6*r0; el=np.arcsin(np.clip(q[:,1]/rho,-1,1)); az=np.arctan2(q[:,0],q[:,2]); k=(np.where(el>0,ku,kd)-1)*(.45+.55*np.exp(-((az*sx-.05)/.55)**2))
        el2=el+w*k*el*np.exp(-(el/.85)**2); r2=rho*(1+(s-1)*w); N=np.stack([np.cos(el2)*np.sin(az),np.sin(el2),np.cos(el2)*np.cos(az)],1)*r2[:,None]; W+=(N-q)*(w>0)[:,None]
    P=W; k=p.get("headsize",1.16); w=smooth(6.55,7.35,P[:,1]+.35*np.clip(P[:,2]-.7,0,1)); o=np.array([0,7.0,.45]); H=o+(P-o)*k
    nx,sh=p.get("neck",.78),p.get("shoulder",.84); low=np.stack([P[:,0]*np.where(np.abs(P[:,0])<.7,nx,nx+(sh-nx)*smooth(.7,1.4,np.abs(P[:,0]))),P[:,1],.45+(P[:,2]-.45)*(nx+(1-nx)*(1-smooth(5.6,6.6,P[:,1])))],1); return low+(H-low)*w[:,None]
def calmlid(V,c,r,n):
    """takes the swelling away under the eye: plain smoothing of the ring below the lower lid"""
    m=np.zeros(len(V)); m[BODY]=1; k=np.zeros(len(V))
    for sx in(1,-1): q=V-c*[sx,1,1]; d=np.linalg.norm(q,axis=1); k=np.maximum(k,smooth(1.10*r,1.35*r,d)*(1-smooth(2.3*r,3.0*r,d))*smooth(.10*r,-.25*r,q[:,1])*(q[:,2]>0))
    m*=k; i,j=_E.T; g=np.maximum(np.bincount(i,minlength=len(V))+np.bincount(j,minlength=len(V)),1)[:,None]
    for _ in range(n): S=np.stack([np.bincount(i,V[j,a],len(V))+np.bincount(j,V[i,a],len(V)) for a in range(3)],1); V=V+.5*m[:,None]*(S/g-V)
    return V
def build(p,exprs=("calm",)):
    """dict name -> vertices (stylised), plus the eyes: centre and radius"""
    N=shape(p); ce,r=ballfit(N); O={}; N=soften(N,ce,p.get("simple",5))
    for e in exprs:
        U=N.copy()
        for n,w in EXPR[e].items(): add(U,n,w)
        O[e]=calmlid(warp(sym(U),p,ce,r),warp(ce[None],p,ce,r)[0],r*p.get("eye",1.08)*p.get("headsize",1.16),p.get("flat",14))
    c2=warp(ce[None],p,ce,r)[0]; k=p.get("headsize",1.16); return O,dict(c=c2,r=(r-.007)*p.get("eye",1.08)*k),N
STUDY=dict(eye_inner_width=28.4,eye_outer_width=94.0,nasion_to_subnasale=54.1,subnasale_to_chin=65.0) # KAU, Jeddah 2015: 168 Saudi adults, mean values
MAN=dict(age=1.,male=1.,weight=-.1,goal=dict(STUDY,nose_width=36.9,mouth_width=53.),face={"eyes/~eye-bag-incr":-.8,"nose/nose-hump-incr":.25,"chin/chin-prominent-incr":.15,"cheek/~cheek-volume-incr":.45,"head/head-fat-incr":.25,"mouth/mouth-upperlip-volume-incr":.35,"mouth/mouth-lowerlip-volume-incr":.35,"eyebrows/eyebrows-trans-up":.35,"nose/nose-volume-incr":.2})
if __name__=="__main__":
    O,e,N=build(MAN,EXPR); print({k:round(float(v),1) for k,v in measure(N).items()}); print(e); print({k:v.shape for k,v in O.items()}); C=O["calm"]; print("left against right, largest difference:",np.abs(C-C[MIR]*[-1,1,1]).max()); print("max mirror gap",np.abs(V0[BODY]-V0[MIR][BODY]*[-1,1,1]).max())
